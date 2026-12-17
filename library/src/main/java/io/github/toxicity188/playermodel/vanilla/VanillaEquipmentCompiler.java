/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.vanilla;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.annotations.SerializedName;
import io.github.toxicity188.playermodel.equipment.EquipmentGeometry;
import io.github.toxicity188.playermodel.equipment.EquipmentRegistry.EquipmentCompiler;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.equipment.EquipmentTexture;
import io.github.toxicity188.playermodel.equipment.TrimTexture;
import io.github.toxicity188.playermodel.internal.AssetReader;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.model.Wing;
import io.github.toxicity188.playermodel.pack.PackResource;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import org.jetbrains.annotations.Nullable;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

import static io.github.toxicity188.playermodel.internal.CustomModelDataLayout.NEUTRAL_TINT;
import static io.github.toxicity188.playermodel.internal.CustomModelDataLayout.RGB_MASK;
import static io.github.toxicity188.playermodel.internal.CustomModelDataLayout.TRIM_COLORS;
import static io.github.toxicity188.playermodel.pack.PackBuilder.UV_SIZE;
import static io.github.toxicity188.playermodel.pack.PackBuilder.object;

final class VanillaEquipmentCompiler {
    /** Source UV dimensions in pixels shared by vanilla armor and wing textures. */
    private static final EquipmentGeometry.UV TEXTURE_UV = new EquipmentGeometry.UV(64, 32);
    /** Horizontal source pixels per item UV unit. */
    private static final double PIXELS_PER_U = TEXTURE_UV.width() / UV_SIZE;
    /** Vertical source pixels per item UV unit. */
    private static final double PIXELS_PER_V = TEXTURE_UV.height() / UV_SIZE;
    /** Equipment layer and texture directory for elytra. */
    private static final String WINGS = "wings";
    private static final String BODY = "humanoid";
    private static final String LEGS = "humanoid_leggings";
    private static final String LEGACY_PALETTES = "textures/trims/color_palettes/";
    private static final String PALETTES = "textures/palettes/trim/";
    private static final String LEGACY_BASE = LEGACY_PALETTES + "trim_palette.png";
    private static final String BASE = "textures/palettes/trim_base.png";
    private final Map<ResourceKey, ResolvedLayers> equipment = new TreeMap<>();
    private final Map<ResourceKey, List<Integer>> colors = new TreeMap<>();
    private final Map<String, byte[]> files;
    private final Map<String, Map<ResourceKey, TrimTexture>> masks = new HashMap<>();

    VanillaEquipmentCompiler(Gson gson, String version, Map<String, byte[]> files) {
        this.files = files;
        var base = "assets/minecraft/" + BASE;
        if (!files.containsKey(base)) base = "assets/minecraft/" + LEGACY_BASE;
        var shades = files.containsKey(base) ? palette(image(base)) : List.<Integer>of();
        for (var kind : List.of(BODY, LEGS)) masks.put(kind, new TreeMap<>());
        files.forEach((path, data) -> {
            var parts = path.split("/", 3);
            var name = parts[2];
            try {
                if (name.startsWith("equipment/")) {
                    var id = key(parts[1], name, "equipment/", ".json");
                    var layers = Layers.parse(gson, data);
                    equipment.put(id, new ResolvedLayers(
                        layers(layers.body(), BODY),
                        layers(layers.legs(), LEGS),
                        layers(layers.wings(), WINGS)
                    ));
                } else if (name.startsWith("textures/entity/equipment/")) {
                    AssetReader.decodePng(data);
                } else if (name.startsWith(PALETTES) || name.startsWith(LEGACY_PALETTES) && !name.equals(LEGACY_BASE)) {
                    var prefix = name.startsWith(PALETTES) ? PALETTES : LEGACY_PALETTES;
                    var id = key(parts[1], name, prefix, ".png");
                    if (colors.putIfAbsent(id, palette(AssetReader.decodePng(data))) != null) {
                        throw new IllegalArgumentException("Duplicate trim palette " + id);
                    }
                } else {
                    for (var kind : masks.keySet()) {
                        var prefix = "textures/trims/entity/" + kind + "/";
                        if (!name.startsWith(prefix)) continue;
                        var mask = TrimTexture.split(AssetReader.decodePng(data), shades);
                        if (!mask.masks().isEmpty()) masks.get(kind).put(key(parts[1], name, prefix, ".png"), mask);
                    }
                }
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("Reading " + path + ": " + e.getMessage(), e);
            }
        });
        if (equipment.isEmpty()) throw new IllegalArgumentException("No equipment definitions in " + version);
    }

    Map<String, PackResource> resources() {
        var result = new TreeMap<String, PackResource>();
        files.forEach((path, bytes) -> result.put(path, new PackResource(path, bytes)));
        return Collections.unmodifiableMap(result);
    }

    private record ResolvedLayers(
        List<EquipmentTexture> body,
        List<EquipmentTexture> legs,
        List<EquipmentTexture> wings
    ) {}

    void compile(EquipmentCompiler compiler) {
        colors.forEach(compiler::palette);
        equipment.forEach((asset, layers) -> {
            try {
                if (!layers.body().isEmpty()) {
                    var body = layers.body();
                    armor(compiler, asset, EquipmentSlot.HEAD, body, PlayerLimb.HEAD);
                    if (!asset.equals(ResourceKey.parse("turtle_scute"))) {
                        armor(
                            compiler,
                            asset,
                            EquipmentSlot.CHEST,
                            body,
                            PlayerLimb.CHEST,
                            PlayerLimb.WAIST,
                            PlayerLimb.LEFT_ARM,
                            PlayerLimb.RIGHT_ARM
                        );
                        armor(compiler, asset, EquipmentSlot.FEET, body, PlayerLimb.LEFT_FORELEG, PlayerLimb.RIGHT_FORELEG);
                    }
                }
                if (!layers.legs().isEmpty()) {
                    armor(
                        compiler,
                        asset,
                        EquipmentSlot.LEGS,
                        layers.legs(),
                        PlayerLimb.HIP,
                        PlayerLimb.LEFT_LEG,
                        PlayerLimb.RIGHT_LEG,
                        PlayerLimb.LEFT_FORELEG,
                        PlayerLimb.RIGHT_FORELEG
                    );
                }
                if (!layers.wings().isEmpty()) wings(compiler, asset, layers.wings());
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("Compiling " + asset + " from assets/" + asset.namespace()
                    + "/equipment/" + asset.path() + ".json: " + e.getMessage(), e);
            }
        });
    }

    private static ResourceKey key(String namespace, String path, String prefix, String suffix) {
        return ResourceKey.of(namespace, path.substring(prefix.length(), path.length() - suffix.length()));
    }

    private BufferedImage image(String path) {
        try {
            return AssetReader.decodePng(files.get(path));
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Reading " + path + ": " + e.getMessage(), e);
        }
    }

    static List<Integer> palette(BufferedImage image) {
        if (image.getWidth() != TRIM_COLORS || image.getHeight() != 1) throw new IllegalArgumentException("Expected an 8x1 palette");
        var colors = new ArrayList<Integer>(TRIM_COLORS);
        for (int x = 0; x < TRIM_COLORS; x++) colors.add(TrimTexture.rgb(image, x, 0));
        return List.copyOf(colors);
    }

    private record Layers(
        @SerializedName("humanoid") @Nullable List<SourceLayer> body,
        @SerializedName("humanoid_leggings") @Nullable List<SourceLayer> legs,
        @Nullable List<SourceLayer> wings
    ) {
        static Layers parse(Gson gson, byte[] data) {
            var layers = Objects.requireNonNull(AssetReader.json(data).getAsJsonObject("layers"), "Missing layers");
            // Gson maps both absent fields and explicit nulls to null. Only absence selects defaults.
            AssetReader.rejectNulls(layers, BODY, LEGS, WINGS);
            for (var kind : List.of(BODY, LEGS, WINGS)) {
                if (!layers.has(kind)) continue;
                for (var entry : layers.getAsJsonArray(kind)) {
                    var layer = entry.getAsJsonObject();
                    AssetReader.rejectNulls(layer, "dyeable");
                    if (layer.has("dyeable")) {
                        AssetReader.rejectNulls(layer.getAsJsonObject("dyeable"), "color_when_undyed");
                    }
                }
            }
            return gson.fromJson(layers, Layers.class);
        }
    }

    private record SourceLayer(
        String texture,
        @Nullable Dye dyeable
    ) {}

    private record Dye(@SerializedName("color_when_undyed") @Nullable Integer color) {}

    private List<EquipmentTexture> layers(@Nullable List<SourceLayer> layers, String type) {
        if (layers == null) return List.of();
        var list = new ArrayList<EquipmentTexture>();
        for (var layer : layers) {
            var key = ResourceKey.parse(layer.texture());
            var path = "assets/" + key.namespace() + "/textures/entity/equipment/" + type + "/" + key.path() + ".png";
            var bytes = files.get(path);
            if (bytes == null) throw new IllegalArgumentException("Missing texture " + path);
            Integer color = null;
            if (layer.dyeable() != null) {
                var value = layer.dyeable().color();
                color = value == null ? NEUTRAL_TINT : value & RGB_MASK;
            }
            list.add(EquipmentTexture.of(Map.of(0, bytes), color));
        }
        if (list.isEmpty()) throw new IllegalArgumentException("Empty layers for " + type);
        return list;
    }

    private void armor(
        EquipmentCompiler compiler,
        ResourceKey asset,
        EquipmentSlot slot,
        List<EquipmentTexture> layers,
        PlayerLimb... limbs
    ) {
        var geometry = new EquipmentGeometry();
        geometry.bindings.put(0, TEXTURE_UV);
        for (var limb : limbs) {
            geometry.limbs.put(limb, List.of(new EquipmentGeometry.Batch(ArmorPreset.geometry(limb, slot), List.of())));
        }
        var definition = compiler.define(asset, slot, geometry, layers);
        masks.get(slot == EquipmentSlot.LEGS ? LEGS : BODY).forEach((key, mask) -> definition.trim(key, 0, mask));
    }

    private static void wings(EquipmentCompiler compiler, ResourceKey asset, List<EquipmentTexture> layers) {
        var geometry = new EquipmentGeometry();
        geometry.bindings.put(0, TEXTURE_UV);
        for (var wing : Wing.values()) {
            boolean left = wing == Wing.LEFT;
            var faces = new JsonObject();
            face(faces, "north", 24, 2, 34, 22, left);
            face(faces, "south", 36, 2, 46, 22, left);
            face(faces, "up", 34, 2, 24, 0, left);
            face(faces, "down", 44, 0, 34, 2, left);
            face(faces, left ? "east" : "west", 22, 2, 24, 22, left);
            face(faces, left ? "west" : "east", 34, 2, 36, 22, left);
            var elements = new JsonArray();
            var from = List.of(left ? 7 : -3, -13, 7);
            var to = List.of(left ? 19 : 9, 9, 11);
            elements.add(object("from", from, "to", to, "faces", faces));
            // Elytra uses a cutout silhouette. Add the reverse winding as in the armor templates.
            var reverse = new JsonObject();
            var opposite = Map.of("east", "west", "west", "east", "north", "south", "south", "north", "up", "down", "down", "up");
            faces.entrySet().forEach(entry -> {
                var face = entry.getValue().getAsJsonObject().deepCopy();
                var uv = face.getAsJsonArray("uv");
                int axis = entry.getKey().equals("up") || entry.getKey().equals("down") ? 0 : 1;
                var first = uv.get(axis);
                uv.set(axis, uv.get(axis + 2));
                uv.set(axis + 2, first);
                reverse.add(opposite.get(entry.getKey()), face);
            });
            elements.add(object("from", to, "to", from, "faces", reverse));
            geometry.wings.put(wing, List.of(new EquipmentGeometry.Batch(elements, List.of())));
        }
        compiler.define(asset, EquipmentSlot.CHEST, geometry, layers);
    }

    private static void face(JsonObject faces, String name, int u, int v, int endU, int endV, boolean left) {
        var uv = List.of(
            (left ? u : endU) / PIXELS_PER_U,
            v / PIXELS_PER_V,
            (left ? endU : u) / PIXELS_PER_U,
            endV / PIXELS_PER_V
        );
        faces.add(name, object("texture", "#0", "uv", uv, "tintindex", 0));
    }
}
