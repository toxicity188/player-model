/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.skin;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.toxicity188.playermodel.equipment.Equipment;
import io.github.toxicity188.playermodel.internal.Inputs;
import io.github.toxicity188.playermodel.internal.Layout;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.model.ModelData;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.pack.Pack;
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

import static io.github.toxicity188.playermodel.pack.Pack.object;

/**
 * Compiles skin presets and indexes their pixels.
 *
 * @hidden
 */
@ApiStatus.Internal
public final class Skins {
    private static final List<Float> ALPHA = List.of(0f, 1f, 2f);
    private final EnumMap<PlayerLimb, Part> classic = new EnumMap<>(PlayerLimb.class);
    private final EnumMap<PlayerLimb, Part> slim = new EnumMap<>(PlayerLimb.class);
    private final Part cape;
    private final boolean binary;

    private final Map<PlayerLimb, Layout> layouts;

    public Skins(Pack pack, boolean binary, Equipment.Compiler compiler, Map<PlayerLimb, Layout> layouts) {
        this.layouts = layouts;
        this.binary = binary;
        var cache = new Models(pack, binary);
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
                skin = pack.condition(Layout.SLIM, pack.composite(thin), skin);
            }
            var layers = new JsonArray();
            layers.add(pack.condition(Layout.SKIN, skin, pack.empty()));
            compiler.append(limb, layers);
            pack.item(layout.key(), pack.composite(layers));
        }
        var models = new JsonArray();
        var attachment = new Layout(pack.itemKey("skin/cape"), Map.of(), 0);
        cape = compile(cache, null, attachment, SkinPreset.CAPE, models);
        pack.item(attachment.key(), pack.composite(models));
    }

    private static String pixel(Pack pack, int argb) {
        var image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < 256; i++) image.setRGB(i % 16, i / 16, argb);
        return pack.texture(Inputs.png(image));
    }

    private record Part(
        Layout layout,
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
            uv.add(16);
            uv.add(16);
            return object(
                "from", vector(x, y, z),
                "to", vector(endX, endY, endZ),
                "faces", object(face, object("uv", uv, "texture", "#0", "tintindex", index))
            );
        }
    }

    private record Overlay(String opaque, String translucent) {}

    private static final class Models {
        private final Pack pack;
        private final JsonObject white;
        private final JsonObject translucent;
        private final Map<List<Pixel>, String> bases = new HashMap<>();
        private final Map<Pixel, Overlay> overlays = new HashMap<>();

        private Models(Pack pack, boolean binary) {
            this.pack = pack;
            var opaque = pixel(pack, 0xFFFFFFFF);
            white = object("0", opaque, "particle", opaque);
            var half = binary ? opaque : pixel(pack, 0x80FFFFFF);
            translucent = binary ? white : object("0", half, "particle", half);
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
        Models cache,
        @Nullable PlayerLimb limb,
        Layout layout,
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
            double inflate = layer == 0 ? 0 : head ? 0.5 : 0.25;
            double x = width * 0.9375 / 2 + inflate;
            double y = height * 0.9375 / 2 + inflate;
            double z = depth * 0.9375 / 2 + inflate;
            double top = 8 + (head || torso ? height * 0.9375 : 0) + inflate;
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
                        pixels.add(uv.u() + u + 64 * (uv.v() + v));
                        double dx = 2 * x / width;
                        double dy = 2 * y / height;
                        double dz = 2 * z / depth;
                        double left = switch (face) {
                            case EAST -> 8 + x;
                            case WEST -> 8 - x;
                            case SOUTH -> 8 - x + u * dx;
                            default -> 8 + x - (u + 1) * dx;
                        };
                        double bottom = cap ? top - (face == Face.UP ? 0 : 2 * y) : top - (v + 1) * dy;
                        double near = (limb == null ? z : 0) + switch (face) {
                            case NORTH -> 8 - z;
                            case SOUTH -> 8 + z;
                            case EAST -> 8 + z - (u + 1) * dz;
                            case WEST -> 8 - z + u * dz;
                            default -> 8 + z - (v + 1) * dz;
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
                            var opaque = pack.reference(overlay.opaque, layout.colors() + index);
                            if (binary) {
                                models.add(pack.condition(layout.overlays() + index - base, opaque, pack.empty()));
                            } else {
                                var entries = new JsonArray(2);
                                entries.add(object("threshold", 1, "model", pack.reference(overlay.translucent, layout.colors() + index)));
                                entries.add(object("threshold", 2, "model", opaque));
                                models.add(object("type", pack.minecraft("range_dispatch"), "property", pack.minecraft("custom_model_data"),
                                    "index", index - base, "fallback", pack.empty(), "entries", entries));
                            }
                        }
                    }
                }
            }
            if (layer == 0) {
                base = pixels.size();
                models.add(cache.base(surface, layout.colors()));
            }
        }
        return new Part(layout, pixels.stream().mapToInt(Integer::intValue).toArray(), base);
    }

    public CompiledParts encode(BufferedImage image, SkinType type, Set<SkinLayer> enabled) {
        Objects.requireNonNull(type);
        if (image.getWidth() != 64 || image.getHeight() != 64 && image.getHeight() != 32) {
            throw new IllegalArgumentException("Expected 64x64 or legacy 64x32 skin");
        }
        int[] pixels = image.getRGB(0, 0, 64, image.getHeight(), new int[4096], 0, 64);
        if (image.getHeight() == 32) {
            mirror(pixels, 0, 16);
            mirror(pixels, 40, 32);
        }
        var result = new EnumMap<PlayerLimb, ModelData>(PlayerLimb.class);
        (type == SkinType.SLIM ? slim : classic).forEach((limb, part) ->
            result.put(limb, encode(part, pixels, enabled.contains(limb.layer()), type == SkinType.SLIM)));
        return new CompiledParts(layouts, null, result, Map.of());
    }

    public ModelData cape(BufferedImage image) {
        if (image.getWidth() != 64 || image.getHeight() != 32 && image.getHeight() != 64) {
            throw new IllegalArgumentException("Expected 64x32 or 64x64 cape");
        }
        return encode(cape, image.getRGB(0, 0, 64, 17, null, 0, 64), true, false);
    }

    private ModelData encode(Part part, int[] pixels, boolean visible, boolean narrow) {
        int offset = part.layout.colors();
        var colors = new Integer[offset + part.pixels.length];
        Arrays.fill(colors, 0, offset, 0xFFFFFF);
        int count = part.pixels.length - part.base;
        int start = part == cape ? 0 : part.layout.overlays();
        var flags = new Boolean[start + (binary ? count : 0)];
        if (part != cape) {
            Arrays.fill(flags, false);
            flags[Layout.SKIN] = true;
            flags[Layout.SLIM] = narrow;
        }
        var floats = new Float[binary ? 0 : count];
        for (int i = 0; i < part.pixels.length; i++) {
            int argb = pixels[part.pixels[i]];
            colors[offset + i] = argb & 0xFFFFFF;
            if (i < part.base) continue;
            int alpha = visible ? argb >>> 24 : 0;
            if (binary) flags[start + i - part.base] = alpha > 0;
            else floats[i - part.base] = ALPHA.get(Math.round(alpha / 255f * 2));
        }
        return new ModelData(part.layout.key(), List.of(), List.of(colors), List.of(floats), List.of(flags));
    }

    private static void mirror(int[] pixels, int source, int target) {
        for (int x = 0; x < 16; x++) {
            for (int y = x < 4 || x >= 12 ? 4 : 0; y < 16; y++) {
                pixels[(48 + y) * 64 + target + (x ^ 3)] = pixels[(16 + y) * 64 + source + x];
            }
        }
    }
}
