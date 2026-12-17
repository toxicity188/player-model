/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.skin;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.toxicity188.playermodel.equipment.EquipmentRegistry.EquipmentCompiler;
import io.github.toxicity188.playermodel.internal.AssetReader;
import io.github.toxicity188.playermodel.internal.CustomModelDataLayout;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.model.ModelData;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.pack.PackBuilder;
import io.github.toxicity188.playermodel.skin.SkinPreset.Face;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static io.github.toxicity188.playermodel.pack.PackBuilder.MODEL_CENTER;
import static io.github.toxicity188.playermodel.pack.PackBuilder.UV_SIZE;
import static io.github.toxicity188.playermodel.pack.PackBuilder.object;
import static io.github.toxicity188.playermodel.skin.SkinPreset.LIMB_WIDTH;

/**
 * Compiles skin presets and indexes their pixels.
 *
 * @hidden
 */
@ApiStatus.Internal
public final class SkinCompiler {
    /** Model units per skin pixel. The rig fits 16 skin pixels into 15 model units. */
    private static final double PIXEL_SCALE = 15.0 / 16.0;
    /** Extra model units on each side of the head for the hat layer. */
    private static final double HAT_INFLATE = 0.5;
    /** Extra model units on each side of the torso and limbs for clothing. */
    private static final double CLOTHING_INFLATE = 0.25;
    /** Side length in pixels of each solid texture used for tinted faces. */
    private static final int TEXTURE_SIZE = 16;
    /** Row stride in pixels for both skin and cape images. */
    private static final int IMAGE_WIDTH = 64;
    /** Height in pixels of a full skin or a square cape image. */
    private static final int FULL_HEIGHT = 64;
    /** Height in pixels of a legacy skin or a rectangular cape image. */
    private static final int SHORT_HEIGHT = 32;
    /** Side length of an unfolded legacy limb in pixels, with four faces across. */
    private static final int LIMB_REGION = 4 * LIMB_WIDTH;
    /** First CMD threshold for a visible, half-opacity overlay pixel. */
    private static final int TRANSLUCENT = 1;
    /** Highest CMD threshold and upper bound when quantizing an alpha byte. */
    private static final int OPAQUE = 2;
    /** Shared CMD floats indexed by the quantized overlay alpha. */
    private static final List<Float> ALPHA = List.of(0f, (float) TRANSLUCENT, (float) OPAQUE);

    private final EnumMap<PlayerLimb, Part> classic = new EnumMap<>(PlayerLimb.class);
    private final EnumMap<PlayerLimb, Part> slim = new EnumMap<>(PlayerLimb.class);
    private final Part cape;
    private final boolean binaryOverlays;

    private final Map<PlayerLimb, CustomModelDataLayout> layouts;

    public SkinCompiler(
        PackBuilder pack,
        boolean binaryOverlays,
        EquipmentCompiler compiler,
        Map<PlayerLimb, CustomModelDataLayout> layouts
    ) {
        this.layouts = layouts;
        this.binaryOverlays = binaryOverlays;
        var cache = new SkinModelCache(pack, binaryOverlays);
        for (var limb : PlayerLimb.values()) {
            var preset = SkinPreset.of(limb, SkinType.CLASSIC);
            var narrow = SkinPreset.of(limb, SkinType.SLIM);
            var layout = layouts.get(limb);
            var normal = new JsonArray();
            classic.put(limb, compile(cache, limb, layout, preset, normal));
            var skin = pack.composite(normal);
            if (narrow.equals(preset)) {
                slim.put(limb, classic.get(limb));
            } else {
                var thin = new JsonArray();
                slim.put(limb, compile(cache, limb, layout, narrow, thin));
                skin = pack.condition(CustomModelDataLayout.SLIM, pack.composite(thin), skin);
            }
            var layers = new JsonArray();
            layers.add(pack.condition(CustomModelDataLayout.SKIN, skin, pack.empty()));
            compiler.appendSelectors(limb, layers);
            pack.item(layout.key(), pack.composite(layers));
        }
        var models = new JsonArray();
        var attachment = new CustomModelDataLayout(pack.itemKey("skin/cape"), Map.of(), 0);
        cape = compile(cache, null, attachment, SkinPreset.CAPE, models);
        pack.item(attachment.key(), pack.composite(models));
    }

    private static String pixel(PackBuilder pack, int argb) {
        var image = new BufferedImage(TEXTURE_SIZE, TEXTURE_SIZE, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < TEXTURE_SIZE * TEXTURE_SIZE; i++) {
            image.setRGB(i % TEXTURE_SIZE, i / TEXTURE_SIZE, argb);
        }
        return pack.texture(AssetReader.encodePng(image));
    }

    private record Part(
        CustomModelDataLayout layout,
        int[] pixels,
        int base
    ) {}

    // Source UVs and overlay CMD indices belong to the limb, not to the shared model.
    private record Pixel(
        String face,
        double x,
        double y,
        double z,
        double endX,
        double endY,
        double endZ
    ) {
        private static JsonArray vector(double x, double y, double z) {
            var values = new JsonArray(3);
            values.add(x);
            values.add(y);
            values.add(z);
            return values;
        }

        JsonObject element(int index) {
            var uv = new JsonArray(4);
            uv.add(0);
            uv.add(0);
            uv.add(UV_SIZE);
            uv.add(UV_SIZE);
            return object(
                "from", vector(x, y, z),
                "to", vector(endX, endY, endZ),
                "faces", object(face, object("uv", uv, "texture", "#0", "tintindex", index))
            );
        }
    }

    private record Overlay(String opaque, String translucent) {}

    private static final class SkinModelCache {
        private final PackBuilder pack;
        private final JsonObject white;
        private final JsonObject translucent;
        private final Map<List<Pixel>, String> bases = new HashMap<>();
        private final Map<Pixel, Overlay> overlays = new HashMap<>();

        private SkinModelCache(PackBuilder pack, boolean binaryOverlays) {
            this.pack = pack;
            var opaque = pixel(pack, 0xFFFFFFFF);
            white = object("0", opaque, "particle", opaque);
            var half = binaryOverlays ? opaque : pixel(pack, 0x80FFFFFF);
            translucent = binaryOverlays ? white : object("0", half, "particle", half);
        }

        private JsonObject base(List<Pixel> pixels, int offset) {
            var id = bases.computeIfAbsent(pixels, surface -> {
                var elements = new JsonArray(surface.size());
                for (int i = 0; i < surface.size(); i++) elements.add(surface.get(i).element(i));
                return pack.model(elements, white, List.of());
            });
            var tints = new JsonArray(pixels.size());
            for (int i = 0; i < pixels.size(); i++) tints.add(pack.tint(offset + i));
            return pack.reference(id, tints);
        }

        private Overlay overlay(Pixel pixel) {
            var elements = new JsonArray(1);
            elements.add(pixel.element(0));
            var id = pack.model(elements, white, List.of());
            // The opaque pixel already owns the geometry. A separate parent would cost another file.
            return new Overlay(id, translucent == white ? id : pack.child(id, translucent));
        }
    }

    private Part compile(
        SkinModelCache cache,
        @Nullable PlayerLimb limb,
        CustomModelDataLayout layout,
        SkinPreset preset,
        JsonArray models
    ) {
        var pack = cache.pack;
        boolean head = limb == PlayerLimb.HEAD;
        boolean torso = limb != null && limb.layer() == SkinLayer.JACKET;
        int width = preset.width();
        int height = preset.height();
        int depth = preset.depth();
        var pixels = new ArrayList<Integer>();
        int base = 0;
        for (int layer = 0; layer < (preset.overlay() == null ? 1 : 2); layer++) {
            double inflate = layer == 0 ? 0 : head ? HAT_INFLATE : CLOTHING_INFLATE;
            double x = width * PIXEL_SCALE / 2 + inflate;
            double y = height * PIXEL_SCALE / 2 + inflate;
            double z = depth * PIXEL_SCALE / 2 + inflate;
            double top = MODEL_CENTER + (head || torso ? height * PIXEL_SCALE : 0) + inflate;
            var surface = new ArrayList<Pixel>();
            for (var entry : preset.faces(layer != 0).entrySet()) {
                var face = entry.getKey();
                var faceName = face.name().toLowerCase(Locale.ROOT);
                var uv = entry.getValue();
                boolean side = face == Face.EAST || face == Face.WEST;
                boolean cap = face == Face.UP || face == Face.DOWN;
                int columns = side ? depth : width;
                int rows = cap ? depth : height;
                for (int u = 0; u < columns; u++) {
                    for (int v = 0; v < rows; v++) {
                        int index = pixels.size();
                        pixels.add(uv.u() + u + IMAGE_WIDTH * (uv.v() + v));
                        double dx = 2 * x / width;
                        double dy = 2 * y / height;
                        double dz = 2 * z / depth;
                        double left = switch (face) {
                            case EAST -> MODEL_CENTER + x;
                            case WEST -> MODEL_CENTER - x;
                            case SOUTH -> MODEL_CENTER - x + u * dx;
                            default -> MODEL_CENTER + x - (u + 1) * dx;
                        };
                        double bottom = cap ? top - (face == Face.UP ? 0 : 2 * y) : top - (v + 1) * dy;
                        double near = (limb == null ? z : 0) + switch (face) {
                            case NORTH -> MODEL_CENTER - z;
                            case SOUTH -> MODEL_CENTER + z;
                            case EAST -> MODEL_CENTER + z - (u + 1) * dz;
                            case WEST -> MODEL_CENTER - z + u * dz;
                            default -> MODEL_CENTER + z - (v + 1) * dz;
                        };
                        var pixel = new Pixel(
                            faceName,
                            left,
                            bottom,
                            near,
                            left + (side ? 0 : dx),
                            bottom + (cap ? 0 : dy),
                            near + (side || cap ? dz : 0)
                        );
                        if (layer == 0) {
                            surface.add(pixel);
                        } else {
                            var overlay = cache.overlays.computeIfAbsent(pixel, cache::overlay);
                            var opaque = pack.reference(overlay.opaque, layout.skinColorOffset() + index);
                            if (binaryOverlays) {
                                models.add(pack.condition(layout.overlayFlagOffset() + index - base, opaque, pack.empty()));
                            } else {
                                var entries = new JsonArray(2);
                                entries.add(object("threshold", TRANSLUCENT, "model",
                                    pack.reference(overlay.translucent, layout.skinColorOffset() + index)));
                                entries.add(object("threshold", OPAQUE, "model", opaque));
                                models.add(object("type", pack.minecraft("range_dispatch"), "property", pack.minecraft("custom_model_data"),
                                    "index", index - base, "fallback", pack.empty(), "entries", entries));
                            }
                        }
                    }
                }
            }
            if (layer == 0) {
                base = pixels.size();
                models.add(cache.base(surface, layout.skinColorOffset()));
            }
        }
        return new Part(layout, pixels.stream().mapToInt(Integer::intValue).toArray(), base);
    }

    public CompiledParts encode(BufferedImage image, SkinType type, Set<SkinLayer> enabled) {
        Objects.requireNonNull(type);
        if (image.getWidth() != IMAGE_WIDTH || image.getHeight() != FULL_HEIGHT && image.getHeight() != SHORT_HEIGHT) {
            throw new IllegalArgumentException("Expected 64x64 or legacy 64x32 skin");
        }
        int[] pixels = image.getRGB(0, 0, IMAGE_WIDTH, image.getHeight(), new int[IMAGE_WIDTH * FULL_HEIGHT], 0, IMAGE_WIDTH);
        if (image.getHeight() == SHORT_HEIGHT) {
            mirror(pixels, SkinPreset.RIGHT_LEG_UV, SkinPreset.LEFT_LEG_UV);
            mirror(pixels, SkinPreset.RIGHT_ARM_UV, SkinPreset.LEFT_ARM_UV);
        }
        var result = new EnumMap<PlayerLimb, ModelData>(PlayerLimb.class);
        (type == SkinType.SLIM ? slim : classic).forEach((limb, part) ->
            result.put(limb, encode(part, pixels, enabled.contains(limb.layer()), type == SkinType.SLIM)));
        return new CompiledParts(layouts, null, result, Map.of());
    }

    public ModelData cape(BufferedImage image) {
        if (image.getWidth() != IMAGE_WIDTH || image.getHeight() != SHORT_HEIGHT && image.getHeight() != FULL_HEIGHT) {
            throw new IllegalArgumentException("Expected 64x32 or 64x64 cape");
        }
        int rows = SkinPreset.CAPE.depth() + SkinPreset.CAPE.height();
        return encode(cape, image.getRGB(0, 0, IMAGE_WIDTH, rows, null, 0, IMAGE_WIDTH), true, false);
    }

    private ModelData encode(Part part, int[] pixels, boolean visible, boolean narrow) {
        int offset = part.layout.skinColorOffset();
        var colors = new Integer[offset + part.pixels.length];
        Arrays.fill(colors, 0, offset, CustomModelDataLayout.NEUTRAL_TINT);
        int count = part.pixels.length - part.base;
        int start = part == cape ? 0 : part.layout.overlayFlagOffset();
        var flags = new Boolean[start + (binaryOverlays ? count : 0)];
        if (part != cape) {
            Arrays.fill(flags, false);
            flags[CustomModelDataLayout.SKIN] = true;
            flags[CustomModelDataLayout.SLIM] = narrow;
        }
        var floats = new Float[binaryOverlays ? 0 : count];
        for (int i = 0; i < part.pixels.length; i++) {
            int argb = pixels[part.pixels[i]];
            colors[offset + i] = argb & CustomModelDataLayout.RGB_MASK;
            if (i < part.base) continue;
            int alpha = visible ? argb >>> 24 : 0;
            if (binaryOverlays) flags[start + i - part.base] = alpha > 0;
            else floats[i - part.base] = ALPHA.get(Math.round(alpha / 255f * OPAQUE));
        }
        return new ModelData(part.layout.key(), List.of(), List.of(colors), List.of(floats), List.of(flags));
    }

    private static void mirror(int[] pixels, SkinPreset.UV source, SkinPreset.UV target) {
        for (int x = 0; x < LIMB_REGION; x++) {
            int start = x < LIMB_WIDTH || x >= LIMB_REGION - LIMB_WIDTH ? LIMB_WIDTH : 0;
            for (int y = start; y < LIMB_REGION; y++) {
                pixels[(target.v() + y) * IMAGE_WIDTH + target.u() + (x ^ (LIMB_WIDTH - 1))] =
                    pixels[(source.v() + y) * IMAGE_WIDTH + source.u() + x];
            }
        }
    }
}
