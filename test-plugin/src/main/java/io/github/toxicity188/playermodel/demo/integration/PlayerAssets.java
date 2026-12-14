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
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.model.CompiledParts;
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
import java.util.Objects;
import java.util.stream.IntStream;

record PlayerAssets(
    PlayerModel model,
    CompiledParts initialSkin,
    Path client,
    List<ModelAsset> rigs
) {
    private static final Gson GSON = new GsonBuilder().setStrictness(Strictness.STRICT).disableHtmlEscaping().create();
    private static final int LIMIT = 8 << 20;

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
        var rigs = new ArrayList<ModelAsset>();
        try (var paths = Files.walk(root, 64)) {
            for (var file : paths.sorted().toList()) {
                if (Files.isSymbolicLink(file)) throw new IOException("Symbolic link " + file);
                if (!Files.isRegularFile(file)) continue;
                var relative = root.relativize(file);
                var name = file.getFileName().toString();
                if (relative.startsWith(overrides)) {
                    files.put(relative.subpath(2, relative.getNameCount()).toString().replace('\\', '/'), read(root, file));
                    continue;
                }
                if (relative.getNameCount() == 2 && relative.startsWith("models") && name.endsWith(".bbmodel")) {
                    rigs.add(ModelAsset.of(name.substring(0, name.length() - 8), read(root, file)));
                }
                if (relative.getNameCount() < 4 || !relative.startsWith("assets")) continue;
                var kind = relative.getName(2).toString();
                var path = relative.subpath(3, relative.getNameCount()).toString().replace('\\', '/');
                var namespace = relative.getName(1).toString();
                if (kind.equals("definitions") && name.endsWith(".json")) {
                    var asset = ResourceKey.of(namespace, path.substring(0, path.length() - 5));
                    try {
                        var json = new String(read(root, file), StandardCharsets.UTF_8);
                        for (var entry : GSON.fromJson(json, Binding[].class)) bind(root, builder, asset, entry);
                    } catch (RuntimeException e) {
                        throw new IllegalArgumentException(file + " " + e.getMessage(), e);
                    }
                } else if (kind.equals("palettes") && name.endsWith(".png")) {
                    var key = ResourceKey.of(namespace, path.substring(0, path.length() - 4));
                    var image = png(read(root, file), 8, 1, file.toString());
                    builder.trimPalette(key, IntStream.range(0, 8).map(x -> image.getRGB(x, 0) & 0xFFFFFF).boxed().toList());
                }
            }
        }
        if (rigs.isEmpty()) throw new IOException("No player rigs in " + root.resolve("models"));
        var model = builder.vanillaAssets(files.isEmpty() ? vanilla : VanillaAssets.of(version, files)).build();
        try (var input = Objects.requireNonNull(PlayerAssets.class.getResourceAsStream("/classic.png"))) {
            return new PlayerAssets(model, model.skin(ImageIO.read(input), SkinType.CLASSIC), jar, List.copyOf(rigs));
        }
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
