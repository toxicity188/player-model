/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.demo.integration;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.Strictness;
import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.demo.GalleryPlugin;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.model.ModelData;
import io.github.toxicity188.playermodel.model.RotationMode;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import io.github.toxicity188.playermodel.skin.SkinType;
import io.github.toxicity188.playermodel.vanilla.VanillaAssets;
import kr.toxicity.model.api.data.ModelAsset;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.IntStream;

record PlayerAssets(
    PlayerModel model,
    Map<String, BufferedImage> skins,
    Map<String, ModelData> capes,
    Path client,
    List<ModelAsset> rigs
) {
    private static final Gson GSON = new GsonBuilder().setStrictness(Strictness.STRICT).disableHtmlEscaping().create();
    /** Maximum bytes read from an individual local asset. */
    private static final int LIMIT = 8 << 20;
    /** Number of pixels in a single row of trim palette colors. */
    private static final int TRIM_COLORS = 8;
    /** Suffix excluded from texture keys. */
    private static final String PNG_SUFFIX = ".png";
    /** Suffix excluded from rig identifiers. */
    private static final String MODEL_SUFFIX = ".bbmodel";
    /** Suffix excluded from equipment definition keys. */
    private static final String DEFINITION_SUFFIX = ".json";

    private record Binding(
        String slot,
        String kind,
        String key,
        int binding,
        String image
    ) {}

    static void install(Path root) throws IOException {
        if (Files.exists(root)) return;
        Files.createDirectories(root.resolve("vanilla"));
        copy(root.resolve("models/pm_player.bbmodel"), "pm_player.bbmodel");
        var rpg = root.resolve("assets/rpg");
        for (var name : List.of("aegis", "ranger", "arcanist")) {
            var base = "assets/rpg/equipment/" + name;
            copy(rpg.resolve("equipment/" + name + ".bbmodel"), base + ".bbmodel");
            copy(rpg.resolve("textures/" + name + ".png"), base + "_dusk.png");
            copy(rpg.resolve("trim_textures/" + name + ".png"), base + "_trim.png");
            var file = rpg.resolve("definitions/" + name + ".json");
            Files.createDirectories(file.getParent());
            Files.writeString(file, """
                [
                    {"slot":"all","kind":"texture","key":"rpg:dusk","binding":0,"image":"rpg:%1$s"},
                    {"slot":"all","kind":"trim","key":"rpg:filigree","binding":0,"image":"rpg:%1$s"}
                ]
                """.formatted(name));
        }
    }

    private static void copy(Path file, String resource) throws IOException {
        Files.createDirectories(file.getParent());
        try (var stream = Objects.requireNonNull(PlayerAssets.class.getResourceAsStream("/" + resource))) {
            Files.copy(stream, file);
        }
    }

    static PlayerAssets load(Path root, String version) throws IOException {
        var jar = root.resolve("vanilla/" + version + ".jar");
        if (!Files.exists(jar)) jar = root.resolveSibling(version + ".jar");
        var builder = PlayerModel.builder()
            .gson(GSON)
            .namespace("pmtest")
            .targetVersion(version)
            .rotationMode(RotationMode.FREE)
            .obfuscate(true)
            .equipmentDirectory(root);
        var vanilla = VanillaAssets.fromJar(version, jar);
        var overrides = Path.of("vanilla", version, "assets");
        var files = new HashMap<String, byte[]>();
        if (Files.isDirectory(root.resolve(overrides))) {
            vanilla.extract().forEach((path, resource) -> files.put(path, resource.bytes()));
        }
        var skins = new HashMap<String, BufferedImage>();
        var capes = new HashMap<String, BufferedImage>();
        for (var type : List.of("classic", "slim")) {
            try (var input = Objects.requireNonNull(PlayerAssets.class.getResourceAsStream("/" + type + ".png"))) {
                skins.put("file:" + type, ImageIO.read(input));
            }
        }
        capes.put("file:sample", GalleryPlugin.sampleCape());
        var rigs = new ArrayList<ModelAsset>();
        try (var paths = Files.walk(root, 64)) {
            for (var file : paths.sorted().toList()) {
                if (Files.isSymbolicLink(file)) throw new IOException("Symbolic link " + file);
                if (!Files.isRegularFile(file)) continue;
                var relative = root.relativize(file);
                var name = file.getFileName().toString();
                if (relative.getNameCount() == 2 && (relative.startsWith("skins") || relative.startsWith("capes"))
                    && name.matches("[a-z0-9_-]+\\.png")) {
                    var images = relative.startsWith("skins") ? skins : capes;
                    var key = "file:" + name.substring(0, name.length() - PNG_SUFFIX.length());
                    var image = png(read(root, file), GalleryPlugin.IMAGE_SIZE, GalleryPlugin.IMAGE_SIZE, name);
                    if (image.getHeight() != GalleryPlugin.SHORT_HEIGHT && image.getHeight() != GalleryPlugin.IMAGE_SIZE) {
                        throw new IOException("Invalid height " + file);
                    }
                    if (images.putIfAbsent(key, image) != null) throw new IOException("Reserved image " + file);
                }
                if (relative.startsWith(overrides)) {
                    files.put(relative.subpath(2, relative.getNameCount()).toString().replace('\\', '/'), read(root, file));
                    continue;
                }
                if (relative.getNameCount() == 2 && relative.startsWith("models") && name.endsWith(MODEL_SUFFIX)) {
                    rigs.add(ModelAsset.of(name.substring(0, name.length() - MODEL_SUFFIX.length()), read(root, file)));
                }
                if (relative.getNameCount() < 4 || !relative.startsWith("assets")) continue;
                var kind = relative.getName(2).toString();
                var path = relative.subpath(3, relative.getNameCount()).toString().replace('\\', '/');
                var namespace = relative.getName(1).toString();
                if (kind.equals("definitions") && name.endsWith(DEFINITION_SUFFIX)) {
                    var asset = ResourceKey.of(namespace, path.substring(0, path.length() - DEFINITION_SUFFIX.length()));
                    try {
                        var json = new String(read(root, file), StandardCharsets.UTF_8);
                        for (var entry : GSON.fromJson(json, Binding[].class)) bind(root, builder, asset, entry);
                    } catch (RuntimeException e) {
                        throw new IllegalArgumentException(file + " " + e.getMessage(), e);
                    }
                } else if (kind.equals("palettes") && name.endsWith(PNG_SUFFIX)) {
                    var key = ResourceKey.of(namespace, path.substring(0, path.length() - PNG_SUFFIX.length()));
                    var image = png(read(root, file), TRIM_COLORS, 1, file.toString());
                    builder.trimPalette(key, IntStream.range(0, TRIM_COLORS)
                        .map(x -> image.getRGB(x, 0) & 0xFFFFFF)
                        .boxed()
                        .toList());
                }
            }
        }
        if (rigs.isEmpty()) throw new IOException("No player rigs in " + root.resolve("models"));
        var model = builder.vanillaAssets(files.isEmpty() ? vanilla : VanillaAssets.of(version, files)).build();
        var encoded = new HashMap<String, ModelData>();
        capes.forEach((name, image) -> encoded.put(name, model.cape(image)));
        return new PlayerAssets(model, Map.copyOf(skins), Map.copyOf(encoded), jar, List.copyOf(rigs));
    }

    CompiledParts skin(String name, SkinType type) {
        var image = skins.get(name);
        if (image == null) throw new IllegalArgumentException("Unknown skin " + name);
        return model.skin(image, type);
    }

    private static void bind(Path root, PlayerModel.Builder builder, ResourceKey asset, Binding entry) throws IOException {
        var key = ResourceKey.parse(entry.key);
        var image = ResourceKey.parse(entry.image);
        var directory = switch (entry.kind) {
            case "texture" -> "textures";
            case "trim" -> "trim_textures";
            default -> throw new IllegalArgumentException("Unknown binding kind " + entry.kind);
        };
        var png = read(root, root.resolve("assets/" + image.namespace() + "/" + directory + "/" + image.path() + ".png"));
        var slots = entry.slot.equals("all") ? EquipmentSlot.values()
            : new EquipmentSlot[] { EquipmentSlot.valueOf(entry.slot.toUpperCase(Locale.ROOT)) };
        for (var slot : slots) {
            if (entry.kind.equals("trim")) builder.trimTexture(asset, slot, key, entry.binding, png);
            else builder.texture(asset, slot, key, entry.binding, png);
        }
    }

    static BufferedImage png(byte[] bytes, int width, int maxHeight, String source) throws IOException {
        try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            var reader = ImageIO.getImageReadersByFormatName("png").next();
            try {
                reader.setInput(input);
                if (reader.getWidth(0) != width || reader.getHeight(0) > maxHeight) {
                    throw new IOException("Invalid PNG dimensions " + source);
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }

    private static byte[] read(Path root, Path file) throws IOException {
        if (!file.toRealPath().startsWith(root.toRealPath())) throw new IOException("Outside asset directory " + file);
        try (var input = Files.newInputStream(file)) {
            var bytes = input.readNBytes(LIMIT + 1);
            if (bytes.length > LIMIT) throw new IOException("Oversized file " + file);
            return bytes;
        }
    }
}
