package io.github.toxicity188.playermodel.equipment;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.toxicity188.playermodel.internal.Inputs;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.model.ModelData;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.model.Wing;
import io.github.toxicity188.playermodel.pack.Pack;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

import static io.github.toxicity188.playermodel.pack.Pack.*;

/**
 * Compiles equipment selectors and stores their runtime lookup table.
 *
 * @hidden
 */
@ApiStatus.Internal
public final class Equipment {
    private record Key(
        ResourceKey asset,
        EquipmentSlot slot
    ) {}

    private record Entry(
        CompiledParts defaults,
        List<Integer> dyes,
        Set<ResourceKey> variants,
        Set<ResourceKey> trims
    ) {}

    private final Map<Key, Entry> entries = new HashMap<>();
    private final Map<ResourceKey, List<Integer>> palettes;

    public Equipment(Compiler compiler) {
        palettes = Map.copyOf(compiler.palettes);
        compiler.definitions.values().forEach(Definition::compile);
        var items = new TreeMap<String, ResourceKey>();
        compiler.items.forEach((path, cases) -> {
            var array = new JsonArray();
            cases.forEach((key, model) -> array.add(object("when", key.toString(), "model", model)));
            items.put(path, compiler.pack.item(path, select(0, array)));
        });
        compiler.definitions.forEach((key, definition) -> {
            var limbs = new EnumMap<PlayerLimb, ModelData>(PlayerLimb.class);
            var wings = new EnumMap<Wing, ModelData>(Wing.class);
            var colors = colors(definition.dyes, null, null);
            Function<String, ModelData> model = path -> new ModelData(
                items.get(path),
                List.of(key.asset.toString()),
                colors,
                List.of(),
                List.of()
            );
            definition.limbs.forEach((limb, path) -> limbs.put(limb, model.apply(path)));
            definition.wings.forEach((wing, path) -> wings.put(wing, model.apply(path)));
            entries.put(key, new Entry(
                new CompiledParts(limbs, wings),
                List.copyOf(definition.dyes),
                Set.copyOf(definition.variants.keySet()),
                Set.copyOf(definition.trims.keySet())
            ));
        });
    }

    public CompiledParts lookup(EquipmentData selection) {
        var entry = entries.get(new Key(selection.asset(), selection.slot()));
        if (entry == null) throw new IllegalArgumentException("Unknown equipment " + selection.asset() + " in " + selection.slot());
        var variant = selection.texture();
        if (variant != null && !entry.variants.contains(variant)) {
            throw new IllegalArgumentException("Unknown texture " + variant + " on " + selection.asset() + " in " + selection.slot());
        }
        if (variant == null && selection.pattern() == null && selection.color() == null) return entry.defaults;
        List<Integer> palette = null;
        if (selection.pattern() != null) {
            if (!entry.trims.contains(selection.pattern())) {
                throw new IllegalArgumentException("Unsupported trim " + selection.pattern() + " on " + selection.asset());
            }
            var material = Objects.requireNonNull(selection.material());
            if (material.equals(selection.asset())) {
                palette = palettes.get(ResourceKey.of(material.namespace(), material.path() + "_darker"));
            }
            if (palette == null) palette = palettes.get(material);
            if (palette == null) throw new IllegalArgumentException("Unknown trim palette " + material);
        }
        var colors = colors(entry.dyes, selection.color(), palette);
        var strings = new ArrayList<String>(3);
        strings.add(selection.asset().toString());
        if (selection.pattern() != null || variant != null) strings.add(Objects.toString(selection.pattern(), ""));
        if (variant != null) strings.add(variant.toString());
        var keys = List.copyOf(strings);
        return new CompiledParts(replace(entry.defaults.parts(), keys, colors), replace(entry.defaults.wings(), keys, colors));
    }

    private static <K> Map<K, ModelData> replace(Map<K, ModelData> parts, List<String> strings, List<Integer> colors) {
        if (parts.isEmpty()) return Map.of();
        var result = new HashMap<K, ModelData>();
        parts.forEach((part, data) -> result.put(part, new ModelData(data.itemModel(), strings, colors, List.of(), List.of())));
        return result;
    }

    private static List<Integer> colors(List<Integer> defaults, Integer dye, List<Integer> palette) {
        var values = new ArrayList<Integer>();
        values.add(dye != null ? dye : defaults.isEmpty() ? 0xFFFFFF : defaults.getFirst());
        values.addAll(palette == null ? Collections.nCopies(8, 0xFFFFFF) : palette);
        for (int i = 1; i < defaults.size(); i++) values.add(dye == null ? defaults.get(i) : dye);
        return List.copyOf(values);
    }

    /**
     * Collects definitions and detects duplicate asset and slot pairs.
     *
     * @hidden
     */
    public static final class Compiler {
        private final Pack pack;
        private final Map<ResourceKey, List<Integer>> palettes = new TreeMap<>();
        private final Map<String, Map<ResourceKey, JsonObject>> items = new TreeMap<>();
        private final Map<Key, Definition> definitions = new HashMap<>();
        private final Map<byte[], String> images = new IdentityHashMap<>();
        private final Map<Overlay, JsonObject> overlays = new HashMap<>();

        public Compiler(Pack pack) {
            this.pack = pack;
        }

        public boolean baseline() {
            return pack.baseline;
        }

        private String image(byte[] png) {
            return images.computeIfAbsent(png, pack::texture);
        }

        public void palette(ResourceKey key, List<Integer> colors) {
            if (palettes.putIfAbsent(key, colors) != null) throw new IllegalArgumentException("Duplicate trim palette " + key);
        }

        public Definition define(ResourceKey asset, EquipmentSlot slot, Geometry geometry, List<Texture> layers) {
            var key = new Key(asset, slot);
            var definition = new Definition(this, key, geometry, layers);
            if (definitions.putIfAbsent(key, definition) != null) {
                throw new IllegalArgumentException("Duplicate equipment " + asset + " in " + slot);
            }
            return definition;
        }

        private Definition definition(ResourceKey asset, EquipmentSlot slot) {
            var definition = definitions.get(new Key(asset, slot));
            if (definition == null) throw new IllegalArgumentException("Unknown equipment " + asset + " in " + slot);
            return definition;
        }

        public void texture(ResourceKey asset, EquipmentSlot slot, ResourceKey variant, int binding, byte[] png) {
            var definition = definition(asset, slot);
            definition.validate(binding, png);
            var images = definition.variants.computeIfAbsent(variant, ignored -> new TreeMap<>());
            if (images.putIfAbsent(binding, png) != null) {
                throw new IllegalArgumentException("Duplicate texture " + variant + " #" + binding + " on " + definition.key);
            }
        }

        public void trimTexture(ResourceKey asset, EquipmentSlot slot, ResourceKey pattern, int binding, byte[] png) {
            var definition = definition(asset, slot);
            var image = definition.validate(binding, png);
            definition.trim(pattern, binding, TrimTexture.split(image, List.of()));
        }
    }

    // Equal geometry and masks share the selector across materials, including vanilla armor.
    private record Overlay(
        List<Geometry.Batch> batches,
        Map<ResourceKey, Map<Integer, TrimTexture>> trims
    ) {}

    /**
     * Compiles one slot after all bindings, variants and overlays have been resolved.
     *
     * @hidden
     */
    public static final class Definition {
        private final Compiler compiler;
        private final Key key;
        private final Geometry geometry;
        private final List<Texture> layers;
        private final Map<ResourceKey, Map<Integer, byte[]>> variants = new TreeMap<>();
        private final Map<ResourceKey, Map<Integer, TrimTexture>> trims = new TreeMap<>();
        private final Map<PlayerLimb, String> limbs = new EnumMap<>(PlayerLimb.class);
        private final Map<Wing, String> wings = new EnumMap<>(Wing.class);
        private final List<Integer> dyes = new ArrayList<>();

        private Definition(Compiler compiler, Key key, Geometry geometry, List<Texture> layers) {
            this.compiler = compiler;
            this.key = key;
            this.geometry = geometry;
            this.layers = layers;
        }

        private BufferedImage validate(int binding, byte[] png) {
            var uv = geometry.bindings.get(binding);
            if (uv == null) throw new IllegalArgumentException("Unknown binding #" + binding + " on " + key);
            BufferedImage image;
            try {
                image = Inputs.image(png);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Reading #" + binding + " on " + key + ": " + e.getMessage(), e);
            }
            if (image.getWidth() * uv.height() != image.getHeight() * uv.width()) {
                throw new IllegalArgumentException("UV aspect mismatch for #" + binding + " on " + key);
            }
            return image;
        }

        public void trim(ResourceKey pattern, int binding, TrimTexture texture) {
            var masks = trims.computeIfAbsent(pattern, ignored -> new TreeMap<>());
            if (masks.putIfAbsent(binding, texture) != null) {
                throw new IllegalArgumentException("Duplicate trim " + pattern + " #" + binding + " on " + key);
            }
        }

        private int dye(int value) {
            int index = dyes.indexOf(value);
            if (index < 0) {
                index = dyes.size();
                dyes.add(value);
            }
            return index == 0 ? 0 : 8 + index;
        }

        private void compile() {
            geometry.limbs.forEach((limb, batches) -> limbs.put(limb, register(limb.name(), batches)));
            geometry.wings.forEach((wing, batches) -> wings.put(wing, register(wing.name(), batches)));
        }

        private String register(String part, List<Geometry.Batch> batches) {
            var models = new JsonArray();
            for (int i = 0; i < layers.size(); i++) {
                var layer = layers.get(i);
                var defaults = base(batches, layer, Map.of());
                if (i == 0 && !variants.isEmpty()) {
                    var cases = new JsonArray();
                    variants.forEach((variant, images) -> {
                        if (batches.stream().noneMatch(batch -> batch.uses(images.keySet()))) return;
                        var model = base(batches, layer, images);
                        if (!defaults.equals(model)) cases.add(object("when", variant.toString(), "model", model));
                    });
                    if (!cases.isEmpty()) {
                        var selector = select(2, cases);
                        selector.add("fallback", defaults);
                        models.add(selector);
                        continue;
                    }
                }
                models.add(defaults);
            }
            if (!trims.isEmpty()) {
                var overlay = new Overlay(batches, trims);
                var selector = compiler.overlays.computeIfAbsent(overlay, ignored -> trimSelector(batches));
                if (selector != null) models.add(selector);
            }
            var path = ("equipment/" + key.slot + "/" + part).toLowerCase(Locale.ROOT);
            // Keep the original single-atlas composite and multi-binding model layouts.
            var model = models.size() == 1 && layers.getFirst().images().size() > 1 ? models.get(0).getAsJsonObject() : composite(models);
            compiler.items.computeIfAbsent(path, ignored -> new TreeMap<>()).put(key.asset, model);
            return path;
        }

        private JsonObject base(List<Geometry.Batch> batches, Texture layer, Map<Integer, byte[]> replacements) {
            var images = new TreeMap<>(layer.images());
            images.putAll(replacements);
            var bindings = new JsonObject();
            var particle = compiler.image(images.firstEntry().getValue());
            // Binding order is part of the content hash.
            if (images.size() > 1) bindings.addProperty("particle", particle);
            images.forEach((index, png) -> bindings.addProperty(index.toString(), compiler.image(png)));
            if (images.size() == 1) bindings.addProperty("particle", particle);
            int tint = layer.dye() == null ? -1 : dye(layer.dye());
            var models = new JsonArray();
            for (var batch : batches) {
                models.add(model(batch.elements(), batch.fixed(), bindings, tint));
            }
            return models.size() == 1 ? models.get(0).getAsJsonObject() : composite(models);
        }

        private JsonObject model(JsonArray elements, List<Double> fixed, JsonObject bindings, int index) {
            var tints = new JsonArray();
            if (index >= 0) tints.add(tint(index));
            return compiler.pack.model(elements, bindings, tints, fixed);
        }

        private @Nullable JsonObject trimSelector(List<Geometry.Batch> batches) {
            var cases = new JsonArray();
            trims.forEach((pattern, masks) -> {
                var models = new JsonArray();
                masks.forEach((binding, texture) -> {
                    for (var batch : batches) {
                        var elements = batch.overlay(binding);
                        if (elements.isEmpty()) continue;
                        texture.masks().forEach((shade, png) -> {
                            var image = compiler.image(png);
                            var bindings = object("0", image, "particle", image);
                            models.add(model(elements, batch.fixed(), bindings, shade));
                        });
                    }
                });
                if (!models.isEmpty()) cases.add(object("when", pattern.toString(), "model", composite(models)));
            });
            return cases.isEmpty() ? null : select(1, cases);
        }
    }
}
