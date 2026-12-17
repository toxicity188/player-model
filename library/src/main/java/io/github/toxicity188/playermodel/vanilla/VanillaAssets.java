/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.vanilla;

import com.google.gson.Gson;
import io.github.toxicity188.playermodel.equipment.EquipmentRegistry.EquipmentCompiler;
import io.github.toxicity188.playermodel.internal.AssetReader;
import io.github.toxicity188.playermodel.pack.PackBuilder;
import io.github.toxicity188.playermodel.pack.PackResource;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import java.util.zip.ZipFile;

/**
 * A versioned local source. Archives are read on extraction or compilation. Supplied arrays are copied immediately.
 * No runtime network access is needed.
 *
 * @since 1.0.0
 */
public final class VanillaAssets {
    private static final URI MANIFEST = URI.create("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json");
    private static final Pattern ASSET = Pattern.compile(
        "assets/[^/]+/(equipment/.+\\.json|textures/(entity/equipment/(humanoid(_leggings)?|wings)|"
            + "trims/entity/humanoid(_leggings)?|trims/color_palettes|palettes/trim)/.+\\.png|textures/palettes/trim_base.png)"
    );
    /** Byte limit for the client download and, separately, all selected uncompressed resources. */
    private static final int ARCHIVE_LIMIT = 128 << 20;
    /** Maximum entry count of the entire client archive before filtering. */
    private static final int MAX_ARCHIVE_ENTRIES = 150_000;
    /** Seconds allowed to establish a connection to the download server. */
    private static final int CONNECT_TIMEOUT_SECONDS = 10;
    /** Separate time budget in seconds for the HTTP response and the streamed body. */
    private static final int DOWNLOAD_TIMEOUT_SECONDS = 30;
    private final String version;
    private final @Nullable Path jar;
    private final Map<String, byte[]> files;

    private record ClientVersion(String id) {}

    private record Manifest(List<Version> versions) {}

    private record Version(
        String id,
        String url,
        String sha1
    ) {}

    private record Metadata(
        @Nullable String id,
        Downloads downloads
    ) {}

    private record Downloads(Client client) {}

    private record Client(
        String url,
        String sha1,
        long size
    ) {}

    private VanillaAssets(String version, @Nullable Path jar, Map<String, byte[]> files) {
        this.version = checkVersion(version);
        this.jar = jar;
        this.files = files;
    }

    /**
     * Checks that the client identifier is a single safe cache file name component.
     *
     * @param version game version
     * @return the unchanged identifier
     * @throws IllegalArgumentException for invalid identifiers
     * @hidden
     */
    @ApiStatus.Internal
    public static String checkVersion(String version) {
        if (!version.matches("[A-Za-z0-9][A-Za-z0-9._-]*")) {
            throw new IllegalArgumentException("Invalid Minecraft version " + version);
        }
        return version;
    }

    /**
     * Registers a local archive without downloading it.
     *
     * @param version exact client identifier
     * @param jar path to a caller-owned client jar, opened on each build
     * @return an offline source for the exact client version and local jar
     * @throws IllegalArgumentException for an invalid client identifier
     * @since 1.0.0
     */
    @Contract(value = "_, _ -> new", pure = true)
    public static @NotNull VanillaAssets fromJar(@NotNull String version, @NotNull Path jar) {
        return new VanillaAssets(version, Objects.requireNonNull(jar), Map.of());
    }

    /**
     * Copies a virtual pack for offline use.
     *
     * @param version exact game version
     * @param files canonical equipment paths and bytes, at most 8 MiB per file and 128 MiB in total
     * @return a snapshot of equipment definitions, PNG layers, masks and palettes keyed by pack path
     * @throws IllegalArgumentException for an invalid identifier, invalid path or size limit violation
     * @since 1.0.0
     */
    public static @NotNull VanillaAssets of(@NotNull String version, @NotNull Map<String, byte[]> files) {
        var copy = new TreeMap<String, byte[]>();
        long total = 0;
        for (var entry : files.entrySet()) {
            byte[] bytes = entry.getValue();
            total += bytes.length;
            if (!ASSET.matcher(entry.getKey()).matches() || bytes.length > AssetReader.LIMIT || total > ARCHIVE_LIMIT) {
                throw new IllegalArgumentException("Invalid or oversized asset " + entry.getKey());
            }
            var path = ResourceKey.of("asset", entry.getKey()).path();
            copy.put(path, bytes.clone());
        }
        return new VanillaAssets(version, null, copy);
    }

    /**
     * Identifies the source client.
     *
     * @return the exact game version
     * @since 1.0.0
     */
    public @NotNull String version() {
        return version;
    }

    /**
     * Reads all supported equipment definitions, layers, wing textures, trim masks and palettes.
     * Validates the complete selection before returning. Performs no downloads or filesystem writes.
     *
     * @return immutable snapshot sorted by original pack path, with unmodified file contents
     * @throws IllegalArgumentException if the source cannot be read or its equipment is invalid
     * @since 1.0.0
     */
    public @NotNull @Unmodifiable Map<String, PackResource> extract() {
        return load(AssetReader.DEFAULT_GSON).resources();
    }

    /**
     * Copies the bounded source files for editing before the compiler parses images and layers.
     * The returned map and each byte array belong to the caller. Compilation validates the merged assets.
     * <pre>{@code
     * var files = assets.copyFiles();
     * files.put(path, png);
     * builder.vanillaAssets(VanillaAssets.of(assets.version(), files));
     * }</pre>
     *
     * @return mutable pack paths and bytes
     * @throws IllegalArgumentException if the archive is invalid
     * @since 2.0.0
     */
    public @NotNull Map<String, byte[]> copyFiles() {
        if (jar != null) return read(AssetReader.DEFAULT_GSON);
        var copy = new TreeMap<String, byte[]>();
        files.forEach((path, bytes) -> copy.put(path, bytes.clone()));
        return copy;
    }

    /**
     * Adds the source to a matching compiler.
     *
     * @param compiler destination
     * @param target expected client version, or null to use the source version
     * @throws IllegalArgumentException for a version mismatch or invalid assets
     * @hidden
     */
    @ApiStatus.Internal
    public void compile(EquipmentCompiler compiler, @Nullable String target) {
        if (target != null && !target.equals(version)) {
            throw new IllegalArgumentException("Client version mismatch: expected " + target + ", got " + version);
        }
        load(compiler.gson()).compile(compiler);
    }

    private VanillaEquipmentCompiler load(Gson gson) {
        return new VanillaEquipmentCompiler(gson, version, read(gson));
    }

    private Map<String, byte[]> read(Gson gson) {
        if (jar == null) return files;
        var entries = new TreeMap<String, byte[]>();
        try (var zip = new ZipFile(jar.toFile())) {
            if (zip.size() > MAX_ARCHIVE_ENTRIES) throw new IOException("Too many client entries");
            var info = zip.getEntry("version.json");
            if (info != null) {
                try (var stream = zip.getInputStream(info)) {
                    var id = gson.fromJson(AssetReader.json(AssetReader.read(stream, AssetReader.LIMIT)), ClientVersion.class).id();
                    if (!version.equals(id)) throw new IOException("Expected " + version + ", got " + id);
                }
            }
            long total = 0;
            var asset = ASSET.matcher("");
            for (var iterator = zip.entries(); iterator.hasMoreElements(); ) {
                var entry = iterator.nextElement();
                var path = entry.getName();
                if (!path.startsWith("assets/") || !asset.reset(path).matches()) continue;
                path = ResourceKey.of("asset", path).path();
                total += entry.getSize();
                if (total > ARCHIVE_LIMIT || entry.getSize() < 0 || entry.getSize() > AssetReader.LIMIT || entries.containsKey(path)) {
                    throw new IOException("Duplicate or oversized client entry " + path);
                }
                try (var stream = zip.getInputStream(entry)) {
                    var bytes = new byte[(int) entry.getSize()];
                    if (stream.readNBytes(bytes, 0, bytes.length) != bytes.length || stream.read() != -1) {
                        throw new IOException("Incorrect entry size " + path);
                    }
                    var checksum = new CRC32();
                    checksum.update(bytes);
                    if (checksum.getValue() != entry.getCrc()) throw new IOException("CRC mismatch for " + path);
                    entries.put(path, bytes);
                }
            }
            return entries;
        } catch (IOException | RuntimeException e) {
            throw new IllegalArgumentException("Reading client " + version + " at " + jar + ": " + e.getMessage(), e);
        }
    }

    /**
     * Consults Mojang metadata, verifies SHA-1 and length, and atomically replaces a bad cache entry.
     *
     * @param version exact client identifier in the Mojang manifest
     * @param cacheDirectory caller-owned cache
     * @return the verified local source
     * @throws IllegalArgumentException for invalid identifiers or malformed metadata
     * @throws UncheckedIOException     on transport, cache or integrity failure
     * @since 1.0.0
     */
    public static @NotNull VanillaAssets download(@NotNull String version, @NotNull Path cacheDirectory) {
        try (var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(CONNECT_TIMEOUT_SECONDS)).build()) {
            return download(version, cacheDirectory, AssetReader.DEFAULT_GSON, http);
        }
    }

    /**
     * Downloads and verifies the exact client using caller-owned dependencies.
     * The HTTP client must disable redirects and remains open. Metadata uses fixed field names.
     *
     * @param version exact client identifier in the Mojang manifest
     * @param cacheDirectory caller-owned cache
     * @param gson metadata binding configuration
     * @param http shared HTTP client with redirects disabled
     * @return verified local source for offline extraction or compilation
     * @throws IllegalArgumentException for invalid identifiers, redirects or malformed metadata
     * @throws UncheckedIOException on interruption, transport, cache or integrity failure
     * @since 1.0.0
     */
    public static @NotNull VanillaAssets download(
        @NotNull String version,
        @NotNull Path cacheDirectory,
        @NotNull Gson gson,
        @NotNull HttpClient http
    ) {
        return download(version, cacheDirectory, gson, http, MANIFEST);
    }

    static VanillaAssets download(String version, Path cache, Gson source, HttpClient http, URI manifest) {
        checkVersion(version);
        if (http.followRedirects() != HttpClient.Redirect.NEVER) {
            throw new IllegalArgumentException("Client downloads require redirects disabled");
        }
        var gson = AssetReader.schema(source);
        try {
            var versions = gson.fromJson(AssetReader.json(fetch(http, manifest, AssetReader.LIMIT)), Manifest.class).versions();
            for (var meta : versions) {
                if (!version.equals(Objects.requireNonNull(meta.id()))) continue;
                var bytes = fetch(http, url(manifest, meta.url()), AssetReader.LIMIT);
                verify(bytes, meta.sha1());
                var metadata = gson.fromJson(AssetReader.json(bytes), Metadata.class);
                if (metadata.id() != null && !version.equals(metadata.id())) {
                    throw new IOException("Expected " + version + ", got " + metadata.id());
                }
                var client = metadata.downloads().client();
                long size = client.size();
                if (size < 1 || size > ARCHIVE_LIMIT) throw new IOException("Invalid client size " + size);
                var hash = client.sha1();
                Files.createDirectories(cache);
                var path = cache.resolve(version + ".jar");
                if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) && Files.size(path) == size) {
                    try (var cached = Files.newInputStream(path)) {
                        if (PackBuilder.digest("SHA-1", AssetReader.read(cached, (int) size)).equals(hash)) return fromJar(version, path);
                    }
                }
                var data = fetch(http, url(manifest, client.url()), (int) size);
                if (data.length != size) throw new IOException("Truncated client");
                verify(data, hash);
                var temp = Files.createTempFile(cache, version, ".part");
                try {
                    Files.write(temp, data);
                    Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } finally {
                    Files.deleteIfExists(temp);
                }
                return fromJar(version, path);
            }
            throw new IOException("Version not in manifest");
        } catch (IOException e) {
            throw new UncheckedIOException("Downloading client " + version + ": " + e.getMessage(), e);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Invalid metadata for " + version, e);
        }
    }

    private static URI url(URI manifest, String value) throws IOException {
        var uri = URI.create(value);
        if (manifest.equals(MANIFEST) && (!"https".equals(uri.getScheme())
            || !("piston-meta.mojang.com".equals(uri.getHost()) || "piston-data.mojang.com".equals(uri.getHost())))) {
            throw new IOException("Unexpected metadata host");
        }
        return uri;
    }

    private static void verify(byte[] bytes, String hash) throws IOException {
        if (!PackBuilder.digest("SHA-1", bytes).equals(hash)) throw new IOException("SHA-1 mismatch");
    }

    private static byte[] fetch(HttpClient http, URI uri, int limit) throws IOException {
        var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(DOWNLOAD_TIMEOUT_SECONDS)).build();
        try {
            var response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (var input = response.body()) {
                int status = response.statusCode();
                if (status != 200) throw new IOException("HTTP " + status + " at " + uri);
                // On Java 21 the request timeout ends when the stream becomes available.
                var body = new FutureTask<>(() -> AssetReader.read(input, limit));
                Thread.startVirtualThread(body);
            return body.get(DOWNLOAD_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            }
        } catch (ExecutionException e) {
            throw new IOException("Reading " + uri, e.getCause());
        } catch (TimeoutException e) {
            throw new IOException("Timed out reading " + uri, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while downloading " + uri, e);
        }
    }
}
