package io.github.toxicity188.playermodel;

import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;

/**
 * A versioned local source. A jar is read only while building, supplied arrays are copied immediately.
 * No runtime network access is needed.
 * @since 1.0.0
 */
public final class VanillaAssets {
    private static final URI MANIFEST = URI.create("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json");
    private static final Pattern ASSET = Pattern.compile(
        "assets/[^/]+/(equipment/.+\\.json|textures/(entity/equipment/(humanoid(_leggings)?|wings)|"
            + "trims/entity/humanoid(_leggings)?|trims/color_palettes|palettes/trim)/.+\\.png|textures/palettes/trim_base.png)"
    );
    private static final int ARCHIVE_LIMIT = 128 << 20;
    final String version;
    private final Path jar;
    private final Map<String, byte[]> files;

    private VanillaAssets(String version, Path jar, Map<String, byte[]> files) {
        this.version = checkVersion(version);
        this.jar = jar;
        this.files = files;
    }

    static String checkVersion(String version) {
        return switch (version) {
            case "1.21.4", "26.3", "26.4" -> version;
            default -> throw new IllegalArgumentException("Unsupported Minecraft version " + version);
        };
    }

    /**
     * Registers a local archive without downloading it.
     * @param version exact game version
     * @param jar client jar path
     * @return an offline source for the exact client version and local jar
     * @since 1.0.0
     */
    public static @NotNull VanillaAssets fromJar(@NotNull String version, @NotNull Path jar) {
        return new VanillaAssets(version, Objects.requireNonNull(jar), Map.of());
    }

    /**
     * Copies a virtual pack for offline use.
     * @param version exact game version
     * @param files canonical pack paths and bytes
     * @return a snapshot of equipment definitions, PNG layers, masks and palettes keyed by pack path
     * @since 1.0.0
     */
    public static @NotNull VanillaAssets of(@NotNull String version, @NotNull Map<String, byte[]> files) {
        var copy = new TreeMap<String, byte[]>();
        long total = 0;
        for (var entry : files.entrySet()) {
            byte[] bytes = entry.getValue();
            total += bytes.length;
            if (!ASSET.matcher(entry.getKey()).matches() || bytes.length > Inputs.LIMIT || total > ARCHIVE_LIMIT) {
                throw new IllegalArgumentException("Invalid or oversized asset " + entry.getKey());
            }
            ResourceKey.of("asset", entry.getKey());
            copy.put(entry.getKey(), bytes.clone());
        }
        return new VanillaAssets(version, null, copy);
    }

    Map<String, byte[]> read() {
        if (jar == null) return files;
        var entries = new TreeMap<String, byte[]>();
        try (var zip = new ZipFile(jar.toFile())) {
            if (zip.size() > 150000) throw new IOException("Too many client entries");
            var info = zip.getEntry("version.json");
            if (info != null) {
                try (var stream = zip.getInputStream(info)) {
                    var id = Inputs.json(Inputs.read(stream, Inputs.LIMIT)).get("id").getAsString();
                    if (!version.equals(id)) throw new IOException("Expected " + version + ", got " + id);
                }
            }
            long total = 0;
            for (var iterator = zip.entries(); iterator.hasMoreElements();) {
                var entry = iterator.nextElement();
                var path = entry.getName();
                if (!ASSET.matcher(path).matches()) continue;
                ResourceKey.of("asset", path);
                total += entry.getSize();
                if (total > ARCHIVE_LIMIT || entry.getSize() < 0 || entries.containsKey(path)) {
                    throw new IOException("Duplicate or oversized client entry " + path);
                }
                try (var stream = zip.getInputStream(entry)) {
                    var bytes = Inputs.read(stream, Inputs.LIMIT);
                    if (bytes.length != entry.getSize()) throw new IOException("Truncated entry " + path);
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
     * @param version exact supported game version
     * @param cacheDirectory caller-owned cache
     * @return the verified local source
     * @throws UncheckedIOException on transport or integrity failure
     */
    public static @NotNull VanillaAssets download(@NotNull String version, @NotNull Path cacheDirectory) {
        return download(version, cacheDirectory, MANIFEST);
    }

    static VanillaAssets download(String version, Path cache, URI manifest) {
        checkVersion(version);
        try {
            var versions = Inputs.json(fetch(manifest, Inputs.LIMIT)).getAsJsonArray("versions");
            for (var element : versions) {
                var meta = element.getAsJsonObject();
                if (!version.equals(meta.get("id").getAsString())) continue;
                var bytes = fetch(url(manifest, meta.get("url").getAsString()), Inputs.LIMIT);
                verify(bytes, meta.get("sha1").getAsString());
                var client = Inputs.json(bytes).getAsJsonObject("downloads").getAsJsonObject("client");
                long size = client.get("size").getAsLong();
                if (size < 1 || size > ARCHIVE_LIMIT) throw new IOException("Invalid client size " + size);
                var hash = client.get("sha1").getAsString();
                Files.createDirectories(cache);
                var path = cache.resolve(version + ".jar");
                if (Files.isRegularFile(path, java.nio.file.LinkOption.NOFOLLOW_LINKS) && Files.size(path) == size) {
                    try (var cached = Files.newInputStream(path)) {
                        if (Pack.digest("SHA-1", Inputs.read(cached, (int) size)).equals(hash)) return fromJar(version, path);
                    }
                }
                var data = fetch(url(manifest, client.get("url").getAsString()), (int) size);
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
        if (!Pack.digest("SHA-1", bytes).equals(hash)) throw new IOException("SHA-1 mismatch");
    }

    private static byte[] fetch(URI uri, int limit) throws IOException {
        var connection = (HttpURLConnection) uri.toURL().openConnection();
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(30000);
        connection.setInstanceFollowRedirects(false);
        try {
            int status = connection.getResponseCode();
            if (status != 200) throw new IOException("HTTP " + status + " at " + uri);
            try (var input = connection.getInputStream()) {
                return Inputs.read(input, limit);
            }
        } finally {
            connection.disconnect();
        }
    }
}
