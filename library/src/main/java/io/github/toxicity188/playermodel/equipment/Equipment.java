/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.equipment;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.toxicity188.playermodel.internal.Inputs;
import io.github.toxicity188.playermodel.internal.Layout;
import io.github.toxicity188.playermodel.internal.Layout.Channel;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.model.ModelData;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.model.RotationMode;
import io.github.toxicity188.playermodel.model.Wing;
import io.github.toxicity188.playermodel.pack.Pack;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

import static io.github.toxicity188.playermodel.pack.Pack.object;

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
        String asset,
        CompiledParts defaults,
        List<Integer> dyes,
        Set<ResourceKey> variants,
        Set<ResourceKey> trims
    ) {}

    private static final Integer WHITE = 0xFFFFFF;
    private final Map<EquipmentSlot, Map<ResourceKey, Entry>> entries = new EnumMap<>(EquipmentSlot.class);
    private final Map<ResourceKey, List<Integer>> palettes;
    private final Map<ResourceKey, Set<EquipmentSlot>> slots;
    private final Map<PlayerLimb, Layout> layouts;
    private final boolean omitMinecraftNamespace;

    public Equipment(Compiler compiler) {
        omitMinecraftNamespace = compiler.pack.omitMinecraftNamespace;
        palettes = Map.copyOf(compiler.palettes);
        var registered = new HashMap<ResourceKey, Set<EquipmentSlot>>();
        for (var slot : EquipmentSlot.values()) entries.put(slot, new HashMap<>());
        layouts = compiler.allocate();
        compiler.definitions.values().forEach(Definition::compile);
        compiler.writeModels();
        var wings = new EnumMap<Wing, ResourceKey>(Wing.class);
        compiler.wings.forEach((wing, cases) -> {
            var id = compiler.pack.itemKey("equipment/chest/" + wing.name().toLowerCase(Locale.ROOT));
            compiler.pack.item(id, compiler.selector(0, cases));
            wings.put(wing, id);
        });
        compiler.definitions.forEach((key, definition) -> {
            var limbs = new EnumMap<PlayerLimb, ModelData>(PlayerLimb.class);
            var attachments = new EnumMap<Wing, ModelData>(Wing.class);
            var colors = colors(definition.dyes, null, null);
            registered.computeIfAbsent(key.asset, ignored -> EnumSet.noneOf(EquipmentSlot.class)).add(key.slot);
            var asset = key.asset.format(omitMinecraftNamespace);
            var strings = List.of(asset);
            definition.geometry.limbs.keySet().forEach(limb ->
                limbs.put(limb, part(limb, key.slot, strings, colors)));
            definition.geometry.wings.keySet().forEach(wing ->
                attachments.put(wing, new ModelData(wings.get(wing), strings, colors, List.of(), List.of())));
            entries.get(key.slot).put(key.asset, new Entry(
                asset,
                new CompiledParts(layouts, key.slot, limbs, attachments),
                List.copyOf(definition.dyes),
                Set.copyOf(definition.variants.keySet()),
                Set.copyOf(definition.trims.keySet())
            ));
        });
        registered.replaceAll((asset, values) -> Set.copyOf(values));
        slots = Map.copyOf(registered);
    }

    public Map<PlayerLimb, Layout> layouts() {
        return layouts;
    }

    public Map<ResourceKey, Set<EquipmentSlot>> slots() {
        return slots;
    }

    public Set<ResourceKey> textures(ResourceKey asset, EquipmentSlot slot) {
        var entry = entries.get(slot).get(asset);
        return entry == null ? Set.of() : entry.variants;
    }

    public Set<ResourceKey> trims(ResourceKey asset, EquipmentSlot slot) {
        var entry = entries.get(slot).get(asset);
        return entry == null ? Set.of() : entry.trims;
    }

    public Map<ResourceKey, List<Integer>> palettes() {
        return palettes;
    }

    public @Nullable CompiledParts lookup(EquipmentData selection) {
        var entry = entries.get(selection.slot()).get(selection.asset());
        if (entry == null) return null;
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
            if (material.equals(variant == null ? selection.asset() : variant)) {
                palette = palettes.get(ResourceKey.of(material.namespace(), material.path() + "_darker"));
            }
            if (palette == null) palette = palettes.get(material);
            if (palette == null) throw new IllegalArgumentException("Unknown trim palette " + material);
        }
        var colors = colors(entry.dyes, selection.color(), palette);
        var pattern = selection.pattern();
        var trim = pattern == null ? "" : pattern.format(omitMinecraftNamespace);
        var keys = variant != null ? List.of(entry.asset, trim, variant.format(omitMinecraftNamespace))
            : pattern != null ? List.of(entry.asset, trim) : List.of(entry.asset);
        var limbs = new EnumMap<PlayerLimb, ModelData>(PlayerLimb.class);
        entry.defaults.parts().keySet().forEach(limb -> limbs.put(limb, part(limb, selection.slot(), keys, colors)));
        var wings = new EnumMap<Wing, ModelData>(Wing.class);
        entry.defaults.wings().forEach((wing, data) ->
            wings.put(wing, new ModelData(data.itemModel(), keys, colors, List.of(), List.of())));
        return new CompiledParts(layouts, selection.slot(), limbs, wings);
    }

    private ModelData part(PlayerLimb limb, EquipmentSlot slot, List<String> keys, List<Integer> colors) {
        var layout = layouts.get(limb);
        var channel = layout.slots().get(slot);
        var flags = new Boolean[layout.overlays()];
        Arrays.fill(flags, false);
        flags[channel.flag()] = true;
        if (channel.index() == 0) return new ModelData(layout.key(), keys, colors, List.of(), List.of(flags));
        var strings = new String[channel.string() + keys.size()];
        Arrays.fill(strings, "");
        for (int i = 0; i < keys.size(); i++) strings[channel.string() + i] = keys.get(i);
        var values = new Integer[channel.color() + colors.size()];
        Arrays.fill(values, WHITE);
        for (int i = 0; i < colors.size(); i++) values[channel.color() + i] = colors.get(i);
        return new ModelData(layout.key(), List.of(strings), List.of(values), List.of(), List.of(flags));
    }

    private static List<Integer> colors(List<Integer> defaults, Integer dye, List<Integer> palette) {
        var values = new Integer[8 + Math.max(1, defaults.size())];
        values[0] = dye != null ? dye : defaults.isEmpty() ? WHITE : defaults.getFirst();
        for (int i = 0; i < 8; i++) values[i + 1] = palette == null ? WHITE : palette.get(i);
        for (int i = 1; i < defaults.size(); i++) values[8 + i] = dye == null ? defaults.get(i) : dye;
        return List.of(values);
    }

    /**
     * Collects definitions and detects duplicate asset and slot pairs.
     *
     * @hidden
     */
    public static final class Compiler {
        private final Pack pack;
        private final RotationMode rotationMode;
        private final Map<ResourceKey, List<Integer>> palettes = new TreeMap<>();
        private final Map<Wing, Map<ResourceKey, Layers>> wings = new EnumMap<>(Wing.class);
        private final Map<PlayerLimb, Map<EquipmentSlot, Map<ResourceKey, Layers>>> items = new EnumMap<>(PlayerLimb.class);
        private final Map<PlayerLimb, Layout> layouts = new EnumMap<>(PlayerLimb.class);
        private final Map<Key, Definition> definitions = new TreeMap<>(Comparator.comparing(Key::asset).thenComparing(Key::slot));
        private final Map<Texture.Png, String> images = new HashMap<>();
        private final Map<Texture.Png, TrimTexture> masks = new HashMap<>();
        private final Map<Geometry.Batch, Map<Bindings, Material>> models = new LinkedHashMap<>();
        private final Map<List<Geometry.Batch>, Map<Integer, List<Geometry.Batch>>> trimGeometry = new HashMap<>();
        private final Map<Overlay, JsonObject> overlays = new HashMap<>();

        public Compiler(Pack pack, RotationMode rotationMode) {
            this.pack = pack;
            this.rotationMode = rotationMode;
        }

        private Map<PlayerLimb, Layout> allocate() {
            for (var limb : PlayerLimb.values()) {
                var widths = new EnumMap<EquipmentSlot, Integer>(EquipmentSlot.class);
                for (var definition : definitions.values()) {
                    if (!definition.geometry.limbs.containsKey(limb)) continue;
                    widths.merge(definition.key.slot, 8 + Math.max(1, definition.dyes.size()), Math::max);
                }
                var slots = new EnumMap<EquipmentSlot, Channel>(EquipmentSlot.class);
                int offset = 0;
                for (var entry : widths.entrySet()) {
                    slots.put(entry.getKey(), new Channel(slots.size(), offset));
                    offset += entry.getValue();
                }
                var key = pack.itemKey("limb/" + limb.name().toLowerCase(Locale.ROOT));
                layouts.put(limb, new Layout(key, Map.copyOf(slots), offset));
                items.put(limb, new EnumMap<>(EquipmentSlot.class));
            }
            return Map.copyOf(layouts);
        }

        private JsonObject selector(int index, Map<ResourceKey, Layers> cases) {
            // Only group the very same compiled selector. Each group still checks the asset ID,
            // so unknown items and slots without a matching trim stay empty.
            var groups = new IdentityHashMap<JsonObject, JsonArray>();
            cases.forEach((key, layers) -> {
                if (layers.trim != null) {
                    groups.computeIfAbsent(layers.trim, ignored -> new JsonArray()).add(key.format(pack.omitMinecraftNamespace));
                }
            });
            var bases = new JsonArray(cases.size());
            var trims = new JsonArray();
            cases.forEach((key, layers) -> {
                var asset = key.format(pack.omitMinecraftNamespace);
                if (layers.trim != null) {
                    var assets = groups.remove(layers.trim);
                    if (assets != null && assets.size() == 1) {
                        layers.base.add(layers.trim);
                    } else if (assets != null) {
                        trims.add(object("when", assets, "model", layers.trim));
                    }
                }
                bases.add(object("when", asset, "model", pack.composite(layers.base)));
            });
            var base = pack.select(index, bases);
            if (trims.isEmpty()) return base;
            var models = new JsonArray(2);
            models.add(base);
            models.add(pack.select(index, trims));
            return pack.composite(models);
        }

        public void append(PlayerLimb limb, JsonArray models) {
            items.get(limb).forEach((slot, cases) -> {
                var channel = layouts.get(limb).slots().get(slot);
                models.add(pack.condition(channel.flag(), selector(channel.string(), cases), pack.empty()));
            });
        }

        public Gson gson() {
            return pack.gson;
        }

        public RotationMode rotationMode() {
            return rotationMode;
        }

        private String image(Texture.Png png) {
            return images.computeIfAbsent(png, key -> pack.texture(key.bytes));
        }

        private JsonObject model(Geometry.Batch batch, Map<Integer, Texture.Png> textures, int tint) {
            var materials = models.computeIfAbsent(batch, ignored -> new LinkedHashMap<>());
            // Allocate texture names in registration order, before grouping models by geometry.
            var material = materials.computeIfAbsent(new Bindings(textures), key ->
                new Material(key.json(this, batch.bindings().getFirst()), new HashMap<>()));
            return material.references.computeIfAbsent(tint, ignored -> new JsonObject());
        }

        // Fill the item references only after all layers and variants have registered their bindings.
        private void writeModels() {
            models.forEach((batch, materials) -> {
                var parent = materials.size() > 1 ? pack.parent(batch.elements(), batch.rotation()) : null;
                materials.values().forEach(material -> {
                    var id = parent == null
                        ? pack.model(batch.elements(), material.bindings, batch.rotation())
                        : pack.child(parent, material.bindings);
                    material.references.forEach((tint, reference) -> pack.bind(reference, id, tint));
                });
            });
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
            if (images.putIfAbsent(binding, new Texture.Png(png)) != null) {
                throw new IllegalArgumentException("Duplicate texture " + variant + " #" + binding + " on " + definition.key);
            }
        }

        public void trimTexture(ResourceKey asset, EquipmentSlot slot, ResourceKey pattern, int binding, byte[] png) {
            var definition = definition(asset, slot);
            var image = definition.validate(binding, png);
            var mask = masks.computeIfAbsent(new Texture.Png(png), ignored -> TrimTexture.split(image, List.of()));
            definition.trim(pattern, binding, mask);
        }
    }

    private record Bindings(Map<Integer, Texture.Png> textures) {
        JsonObject json(Compiler compiler, int first) {
            var bindings = new JsonObject();
            var particle = compiler.image(textures.get(first));
            if (textures.size() > 1) bindings.addProperty("particle", particle);
            textures.forEach((index, png) -> bindings.addProperty(index.toString(), compiler.image(png)));
            if (textures.size() == 1) bindings.addProperty("particle", particle);
            return bindings;
        }
    }

    private record Layers(
        JsonArray base,
        @Nullable JsonObject trim
    ) {}

    private record Material(
        JsonObject bindings,
        Map<Integer, JsonObject> references
    ) {}

    // Equal geometry and masks share the selector across materials, including vanilla armor.
    private record Overlay(
        Channel channel,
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
        private final Map<ResourceKey, Map<Integer, Texture.Png>> variants = new TreeMap<>();
        private final Map<ResourceKey, Map<Integer, TrimTexture>> trims = new TreeMap<>();
        private final List<Integer> dyes = new ArrayList<>();

        private Definition(Compiler compiler, Key key, Geometry geometry, List<Texture> layers) {
            this.compiler = compiler;
            this.key = key;
            this.geometry = geometry;
            this.layers = layers;
            for (var layer : layers) {
                if (layer.dye() != null && !dyes.contains(layer.dye())) dyes.add(layer.dye());
            }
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

        private void compile() {
            geometry.limbs.forEach((limb, batches) -> {
                var channel = compiler.layouts.get(limb).slots().get(key.slot);
                compiler.items.get(limb).computeIfAbsent(key.slot, ignored -> new TreeMap<>())
                    .put(key.asset, register(channel, batches));
            });
            geometry.wings.forEach((wing, batches) ->
                compiler.wings.computeIfAbsent(wing, ignored -> new TreeMap<>())
                    .put(key.asset, register(new Channel(0, 0), batches)));
        }

        private Layers register(Channel channel, List<Geometry.Batch> batches) {
            var models = new JsonArray();
            for (int i = 0; i < layers.size(); i++) {
                var layer = layers.get(i);
                if (i == 0 && !variants.isEmpty()) {
                    var defaults = new JsonArray();
                    appendBase(defaults, channel, batches, layer, Map.of());
                    var cases = new JsonArray();
                    variants.forEach((variant, images) -> {
                        var changed = batches.stream().flatMap(batch -> batch.bindings().stream())
                            .anyMatch(index -> images.containsKey(index) && !images.get(index).equals(layer.images().get(index)));
                        if (!changed) return;
                        var value = variant.format(compiler.pack.omitMinecraftNamespace);
                        var variantModels = new JsonArray();
                        appendBase(variantModels, channel, batches, layer, images);
                        cases.add(object("when", value, "model", compiler.pack.composite(variantModels)));
                    });
                    if (!cases.isEmpty()) {
                        models.add(compiler.pack.select(channel.string() + 2, cases, compiler.pack.composite(defaults)));
                    } else {
                        models.addAll(defaults);
                    }
                } else {
                    appendBase(models, channel, batches, layer, Map.of());
                }
            }
            if (trims.isEmpty()) return new Layers(models, null);
            var overlay = new Overlay(channel, batches, trims);
            var selector = compiler.overlays.computeIfAbsent(overlay, ignored -> trimSelector(channel, batches));
            return new Layers(models, selector);
        }

        private void appendBase(
            JsonArray models,
            Channel channel,
            List<Geometry.Batch> batches,
            Texture layer,
            Map<Integer, Texture.Png> replacements
        ) {
            int dye = dyes.indexOf(layer.dye());
            int tint = dye < 0 ? -1 : channel.color() + (dye == 0 ? 0 : 8 + dye);
            for (var batch : batches) {
                var images = new TreeMap<Integer, Texture.Png>();
                for (var binding : batch.bindings()) {
                    images.put(binding, replacements.getOrDefault(binding, layer.images().get(binding)));
                }
                models.add(compiler.model(batch, images, tint));
            }
        }

        private @Nullable JsonObject trimSelector(Channel channel, List<Geometry.Batch> batches) {
            var cases = new JsonArray();
            var covered = compiler.trimGeometry.computeIfAbsent(batches, ignored -> new HashMap<>());
            trims.forEach((pattern, masks) -> {
                var models = new JsonArray();
                masks.forEach((binding, texture) -> {
                    var targets = covered.computeIfAbsent(binding, index -> batches.stream()
                        .filter(batch -> batch.bindings().contains(index))
                        .map(batch -> batch.overlay(index))
                        .toList());
                    for (var batch : targets) {
                        texture.masks().forEach((shade, png) -> models.add(compiler.model(batch, Map.of(0, png), channel.color() + shade)));
                    }
                });
                if (!models.isEmpty()) {
                    var value = pattern.format(compiler.pack.omitMinecraftNamespace);
                    cases.add(object("when", value, "model", compiler.pack.composite(models)));
                }
            });
            return cases.isEmpty() ? null : compiler.pack.select(channel.string() + 1, cases);
        }
    }
}
