package io.github.toxicity188.playermodel.skin;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.toxicity188.playermodel.internal.Inputs;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.model.ModelData;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.pack.Pack;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import org.jetbrains.annotations.ApiStatus;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static io.github.toxicity188.playermodel.pack.Pack.*;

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
    private final boolean binary;

    public Skins(Pack pack, boolean binary) {
        this.binary = binary;
        var uv = Inputs.preset("skin.json");
        var white = pixel(pack, 0xFFFFFFFF);
        var translucent = binary ? white : pixel(pack, 0x80FFFFFF);
        for (var limb : PlayerLimb.values()) {
            var normal = compile(pack, limb, limb.name(), uv, white, translucent);
            classic.put(limb, normal);
            var name = "SLIM_" + limb;
            slim.put(limb, uv.has(name) ? compile(pack, limb, name, uv, white, translucent) : normal);
        }
    }

    private static String pixel(Pack pack, int argb) {
        var image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < 256; i++) image.setRGB(i % 16, i / 16, argb);
        return pack.texture(Inputs.png(image));
    }

    private record Part(
        ResourceKey key,
        int[] pixels,
        int base
    ) {}

    private Part compile(Pack pack, PlayerLimb limb, String name, JsonObject table, String white, String translucent) {
        var layers = table.getAsJsonArray(name);
        boolean head = limb == PlayerLimb.HEAD;
        boolean torso = limb.layer() == SkinLayer.JACKET;
        int width = head || torso ? 8 : name.startsWith("SLIM") ? 3 : 4;
        int height = head ? 8 : torso ? 4 : 6;
        int depth = head ? 8 : 4;
        var models = new JsonArray();
        var pixels = new ArrayList<Integer>();
        int base = 0;
        for (int layer = 0; layer < 2; layer++) {
            double inflate = layer == 0 ? 0 : head ? 0.5 : 0.25;
            double x = width * 0.9375 / 2 + inflate;
            double y = height * 0.9375 / 2 + inflate;
            double z = depth * 0.9375 / 2 + inflate;
            double top = 8 + (head || torso ? height * 0.9375 : 0) + inflate;
            var elements = new JsonArray();
            var tints = new JsonArray();
            // The preset preserves DynamicUV enum order. U is the outer loop.
            for (var entry : layers.get(layer).getAsJsonObject().entrySet()) {
                var face = entry.getKey();
                var uv = entry.getValue().getAsJsonArray();
                boolean side = face.equals("east") || face.equals("west");
                boolean cap = face.equals("up") || face.equals("down");
                int columns = side ? depth : width;
                int rows = cap ? depth : height;
                for (int u = 0; u < columns; u++) {
                    for (int v = 0; v < rows; v++) {
                        int index = pixels.size();
                        pixels.add(uv.get(0).getAsInt() + u + 64 * (uv.get(1).getAsInt() + v));
                        double dx = 2 * x / width;
                        double dy = 2 * y / height;
                        double dz = 2 * z / depth;
                        double left = switch (face) {
                            case "east" -> 8 + x;
                            case "west" -> 8 - x;
                            case "south" -> 8 - x + u * dx;
                            default -> 8 + x - (u + 1) * dx;
                        };
                        double bottom = cap ? top - (face.equals("up") ? 0 : 2 * y) : top - (v + 1) * dy;
                        double near = switch (face) {
                            case "north" -> 8 - z;
                            case "south" -> 8 + z;
                            case "east" -> 8 + z - (u + 1) * dz;
                            case "west" -> 8 - z + u * dz;
                            default -> 8 + z - (v + 1) * dz;
                        };
                        var element = object(
                            "from", List.of(left, bottom, near),
                            "to", List.of(left + (side ? 0 : dx), bottom + (cap ? 0 : dy), near + (side || cap ? dz : 0)),
                            "faces", object(face, object("uv", List.of(0, 0, 16, 16), "texture", "#0", "tintindex", layer == 0 ? index : 0))
                        );
                        if (layer == 0) {
                            elements.add(element);
                            tints.add(tint(index));
                        } else {
                            var single = new JsonArray();
                            single.add(element);
                            var opaque = pack.model(single, white, index);
                            models.add(binary
                                ? object("type", "minecraft:condition", "property", "minecraft:custom_model_data",
                                "index", index - base, "on_true", opaque, "on_false", empty())
                                : object("type", "minecraft:range_dispatch", "property", "minecraft:custom_model_data",
                                "index", index - base, "fallback", empty(), "entries", List.of(
                                    object("threshold", 1, "model", pack.model(single, translucent, index)),
                                    object("threshold", 2, "model", opaque)
                                )));
                        }
                    }
                }
            }
            if (layer == 0) {
                base = pixels.size();
                models.add(pack.model(elements, object("0", white, "particle", white), tints));
            }
        }
        var key = pack.item("skin/" + name.toLowerCase(Locale.ROOT), composite(models));
        return new Part(key, pixels.stream().mapToInt(Integer::intValue).toArray(), base);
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
        (type == SkinType.SLIM ? slim : classic).forEach((limb, part) -> {
            var colors = new ArrayList<Integer>(part.pixels.length);
            var flags = new ArrayList<Boolean>();
            var floats = new ArrayList<Float>();
            boolean visible = enabled.contains(limb.layer());
            for (int i = 0; i < part.pixels.length; i++) {
                int argb = pixels[part.pixels[i]];
                colors.add(argb & 0xFFFFFF);
                if (i < part.base) continue;
                int alpha = visible ? argb >>> 24 : 0;
                if (binary) flags.add(alpha > 0);
                else floats.add(ALPHA.get(Math.round(alpha / 255f * 2)));
            }
            result.put(limb, new ModelData(part.key, List.of(), colors, floats, flags));
        });
        return new CompiledParts(result, Map.of());
    }

    private static void mirror(int[] pixels, int source, int target) {
        for (int x = 0; x < 16; x++) {
            for (int y = x < 4 || x >= 12 ? 4 : 0; y < 16; y++) {
                pixels[(48 + y) * 64 + target + (x ^ 3)] = pixels[(16 + y) * 64 + source + x];
            }
        }
    }
}
