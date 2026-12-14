package io.github.toxicity188.playermodel.vanilla;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.annotations.SerializedName;
import io.github.toxicity188.playermodel.equipment.Equipment;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.internal.Inputs;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.model.Wing;
import io.github.toxicity188.playermodel.pack.Pack;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import org.jetbrains.annotations.Nullable;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

import static io.github.toxicity188.playermodel.pack.Pack.*;

final class Vanilla {
    private static final String BODY = "humanoid";
    private static final String LEGS = "humanoid_leggings";
    private final Equipment.Compiler compiler;
    private final Pack pack;
    private final Map<String, byte[]> files;
    private final Map<PlayerLimb, JsonArray> templates = new EnumMap<>(PlayerLimb.class);
    private final Map<String, Map<ResourceKey, Map<Integer, String>>> masks = new HashMap<>();
    private final Map<String, JsonObject> trimModels = new HashMap<>();

    Vanilla(Equipment.Compiler compiler, VanillaAssets source) {
        this.compiler = compiler;
        pack = compiler.pack;
        files = source.read();
        var basePath = pack.baseline ? "trims/color_palettes/trim_palette" : "palettes/trim_base";
        var base = files.get("assets/minecraft/textures/" + basePath + ".png");
        var shades = base == null ? List.<Integer>of() : palette(Inputs.image(base));
        var palettes = pack.baseline ? "trims/color_palettes/" : "palettes/trim/";
        for (var limb : PlayerLimb.values()) {
            if (limb.name().endsWith("FOREARM")) continue;
            var file = limb == PlayerLimb.HEAD ? "helmet" : limb.name().toLowerCase(Locale.ROOT);
            templates.put(limb, Inputs.preset("armor/" + file + ".json").getAsJsonArray("elements"));
        }
        for (var kind : List.of(BODY, LEGS)) masks.put(kind, new TreeMap<>());
        var definitions = new TreeMap<ResourceKey, Layers>();
        files.forEach((path, data) -> {
            var parts = path.split("/", 3);
            var name = parts[2];
            try {
                if (name.startsWith("equipment/")) {
                    var id = key(parts[1], name, "equipment/", ".json");
                    definitions.put(id, Layers.parse(data));
                } else if (name.startsWith("textures/" + palettes) && !name.equals("textures/" + basePath + ".png")) {
                    compiler.palette(key(parts[1], name, "textures/" + palettes, ".png"), palette(Inputs.image(data)));
                } else {
                    for (var kind : masks.keySet()) {
                        var prefix = "textures/trims/entity/" + kind + "/";
                        if (!name.startsWith(prefix)) continue;
                        var mask = split(Inputs.image(data), shades);
                        if (!mask.isEmpty()) masks.get(kind).put(key(parts[1], name, prefix, ".png"), mask);
                    }
                }
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("Reading " + path + ": " + e.getMessage(), e);
            }
        });
        if (definitions.isEmpty()) throw new IllegalArgumentException("No equipment definitions in " + source.version);
        definitions.forEach((asset, layers) -> {
            try {
                if (layers.body() != null) {
                    var body = layers(layers.body(), BODY);
                    armor(asset, EquipmentSlot.HEAD, body, PlayerLimb.HEAD);
                    if (!asset.equals(ResourceKey.parse("turtle_scute"))) {
                        armor(asset, EquipmentSlot.CHEST, body, PlayerLimb.CHEST, PlayerLimb.WAIST, PlayerLimb.LEFT_ARM, PlayerLimb.RIGHT_ARM);
                        armor(asset, EquipmentSlot.FEET, body, PlayerLimb.LEFT_FORELEG, PlayerLimb.RIGHT_FORELEG);
                    }
                }
                if (layers.legs() != null) {
                    armor(
                        asset,
                        EquipmentSlot.LEGS,
                        layers(layers.legs(), LEGS),
                        PlayerLimb.HIP,
                        PlayerLimb.LEFT_LEG,
                        PlayerLimb.RIGHT_LEG,
                        PlayerLimb.LEFT_FORELEG,
                        PlayerLimb.RIGHT_FORELEG
                    );
                }
                if (layers.wings() != null) wings(asset, layers(layers.wings(), "wings"));
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("Compiling " + asset + " from assets/" + asset.namespace()
                    + "/equipment/" + asset.path() + ".json: " + e.getMessage(), e);
            }
        });
    }

    private static ResourceKey key(String namespace, String path, String prefix, String suffix) {
        return ResourceKey.of(namespace, path.substring(prefix.length(), path.length() - suffix.length()));
    }

    private static int rgb(BufferedImage image, int x, int y) {
        if (image.getColorModel().getNumColorComponents() == 1) {
            return image.getRaster().getSample(x, y, 0) * 0x010101;
        }
        return image.getRGB(x, y) & 0xFFFFFF;
    }

    static List<Integer> palette(BufferedImage image) {
        if (image.getWidth() != 8 || image.getHeight() != 1) throw new IllegalArgumentException("Expected an 8x1 palette");
        var colors = new ArrayList<Integer>(8);
        for (int x = 0; x < 8; x++) colors.add(rgb(image, x, 0));
        return List.copyOf(colors);
    }

    private Map<Integer, String> split(BufferedImage image, List<Integer> shades) {
        int width = image.getWidth();
        int height = image.getHeight();
        if (width > 512 || height > 512) throw new IllegalArgumentException("Oversized trim mask");
        var images = new TreeMap<Integer, BufferedImage>();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int alpha = image.getRGB(x, y) >>> 24;
                if (alpha == 0) continue;
                int color = rgb(image, x, y);
                int shade = shades.isEmpty() ? 8 - ((color >> 16) + (color >> 8 & 255) + (color & 255)) / 96
                    : shades.indexOf(color) + 1;
                if (shade == 0) throw new IllegalArgumentException("Unmapped trim shade " + Integer.toHexString(color));
                images.computeIfAbsent(shade, ignored -> new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB))
                    .setRGB(x, y, alpha << 24 | 0xFFFFFF);
            }
        }
        var result = new TreeMap<Integer, String>();
        images.forEach((shade, mask) -> result.put(shade, pack.texture(Inputs.png(mask))));
        return result;
    }

    private record Layers(
        @SerializedName("humanoid") @Nullable List<SourceLayer> body,
        @SerializedName("humanoid_leggings") @Nullable List<SourceLayer> legs,
        @Nullable List<SourceLayer> wings
    ) {
        static Layers parse(byte[] data) {
            var layers = Objects.requireNonNull(Inputs.json(data).getAsJsonObject("layers"), "Missing layers");
            // Gson maps both absent fields and explicit nulls to null. Only absence selects defaults.
            Inputs.rejectNulls(layers, BODY, LEGS, "wings");
            for (var kind : List.of(BODY, LEGS, "wings")) {
                if (!layers.has(kind)) continue;
                for (var entry : layers.getAsJsonArray(kind)) {
                    var layer = entry.getAsJsonObject();
                    Inputs.rejectNulls(layer, "dyeable");
                    if (layer.has("dyeable")) {
                        Inputs.rejectNulls(layer.getAsJsonObject("dyeable"), "color_when_undyed");
                    }
                }
            }
            return Inputs.bind(layers, Layers.class);
        }
    }

    private record SourceLayer(
        String texture,
        @Nullable Dye dyeable
    ) {}

    private record Dye(@SerializedName("color_when_undyed") @Nullable Integer color) {}

    private record Layer(
        String texture,
        @Nullable Integer dye
    ) {}

    private List<Layer> layers(List<SourceLayer> layers, String type) {
        var list = new ArrayList<Layer>();
        for (var layer : layers) {
            var key = ResourceKey.parse(layer.texture());
            var path = "assets/" + key.namespace() + "/textures/entity/equipment/" + type + "/" + key.path() + ".png";
            var bytes = files.get(path);
            if (bytes == null) throw new IllegalArgumentException("Missing texture " + path);
            Inputs.image(bytes);
            Integer color = null;
            if (layer.dyeable() != null) {
                var value = layer.dyeable().color();
                color = value == null ? 0xFFFFFF : value & 0xFFFFFF;
            }
            list.add(new Layer(pack.texture(bytes), color));
        }
        if (list.isEmpty()) throw new IllegalArgumentException("Empty layers for " + type);
        return list;
    }

    private void armor(ResourceKey asset, EquipmentSlot slot, List<Layer> layers, PlayerLimb... limbs) {
        boolean leggings = slot == EquipmentSlot.LEGS;
        var patterns = masks.get(leggings ? LEGS : BODY);
        var definition = compiler.define(asset, slot, patterns.keySet());
        for (var limb : limbs) {
            var geometry = new JsonArray();
            for (var entry : templates.get(limb)) {
                var element = entry.getAsJsonObject().deepCopy();
                var faces = element.getAsJsonObject("faces").entrySet();
                if (!faces.iterator().next().getValue().getAsJsonObject().get("texture").getAsString().equals(leggings ? "#1" : "#0")) continue;
                for (var face : faces) face.getValue().getAsJsonObject().addProperty("texture", "#0");
                geometry.add(element);
            }
            var models = new JsonArray();
            for (var layer : layers) {
                int tint = layer.dye == null ? -1 : definition.dye(layer.dye);
                models.add(pack.model(geometry, layer.texture, tint));
            }
            if (!patterns.isEmpty()) {
                models.add(trimModels.computeIfAbsent(slot + "/" + limb, ignored -> {
                    var cases = new JsonArray();
                    patterns.forEach((pattern, textures) -> {
                        var shades = new JsonArray();
                        textures.forEach((index, texture) -> shades.add(pack.model(geometry, texture, index)));
                        cases.add(object("when", pattern.toString(), "model", composite(shades)));
                    });
                    return select(1, cases);
                }));
            }
            definition.add(limb, composite(models));
        }
    }

    private void wings(ResourceKey asset, List<Layer> layers) {
        var definition = compiler.define(asset, EquipmentSlot.CHEST, Set.of());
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
            var models = new JsonArray();
            for (var layer : layers) {
                models.add(pack.model(elements, layer.texture, layer.dye == null ? -1 : definition.dye(layer.dye)));
            }
            definition.add(wing, composite(models));
        }
    }

    private static void face(JsonObject faces, String name, int u, int v, int endU, int endV, boolean left) {
        var uv = List.of((left ? u : endU) / 4.0, v / 2.0, (left ? endU : u) / 4.0, endV / 2.0);
        faces.add(name, object("texture", "#0", "uv", uv, "tintindex", 0));
    }
}
