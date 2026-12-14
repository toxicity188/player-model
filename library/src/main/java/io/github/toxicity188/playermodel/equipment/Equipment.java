package io.github.toxicity188.playermodel.equipment;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.model.ModelData;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.model.Wing;
import io.github.toxicity188.playermodel.pack.Pack;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import org.jetbrains.annotations.ApiStatus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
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
        Set<ResourceKey> trims
    ) {}

    private final Map<Key, Entry> entries = new HashMap<>();
    private final Map<ResourceKey, List<Integer>> palettes;

    public Equipment(Compiler compiler) {
        palettes = Map.copyOf(compiler.palettes);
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
            entries.put(key, new Entry(new CompiledParts(limbs, wings), List.copyOf(definition.dyes), Set.copyOf(definition.trims)));
        });
    }

    public CompiledParts lookup(EquipmentData selection) {
        var entry = entries.get(new Key(selection.asset(), selection.slot()));
        if (entry == null) throw new IllegalArgumentException("Unknown equipment " + selection.asset() + " in " + selection.slot());
        if (selection.pattern() == null && selection.color() == null) return entry.defaults;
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
        var strings = selection.pattern() == null ? List.of(selection.asset().toString())
            : List.of(selection.asset().toString(), selection.pattern().toString());
        return new CompiledParts(replace(entry.defaults.parts(), strings, colors), replace(entry.defaults.wings(), strings, colors));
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
        public final Pack pack;
        private final Map<ResourceKey, List<Integer>> palettes = new TreeMap<>();
        private final Map<String, Map<ResourceKey, JsonObject>> items = new TreeMap<>();
        private final Map<Key, Definition> definitions = new HashMap<>();

        public Compiler(Pack pack) {
            this.pack = pack;
        }

        public void palette(ResourceKey key, List<Integer> colors) {
            palettes.put(key, colors);
        }

        public Definition define(ResourceKey asset, EquipmentSlot slot, Set<ResourceKey> trims) {
            var key = new Key(asset, slot);
            var definition = new Definition(key, trims, items);
            if (definitions.putIfAbsent(key, definition) != null) {
                throw new IllegalArgumentException("Duplicate equipment " + asset + " in " + slot);
            }
            return definition;
        }
    }

    /**
     * Allocates material indices for one asset and slot.
     *
     * @hidden
     */
    public static final class Definition {
        private final Key key;
        private final Set<ResourceKey> trims;
        private final Map<String, Map<ResourceKey, JsonObject>> items;
        private final Map<PlayerLimb, String> limbs = new EnumMap<>(PlayerLimb.class);
        private final Map<Wing, String> wings = new EnumMap<>(Wing.class);
        private final List<Integer> dyes = new ArrayList<>();

        private Definition(Key key, Set<ResourceKey> trims, Map<String, Map<ResourceKey, JsonObject>> items) {
            this.key = key;
            this.trims = trims;
            this.items = items;
        }

        public int dye(int value) {
            int index = dyes.indexOf(value);
            if (index < 0) {
                index = dyes.size();
                dyes.add(value);
            }
            return index == 0 ? 0 : 8 + index;
        }

        public void add(PlayerLimb limb, JsonObject model) {
            limbs.put(limb, register(limb.name(), model));
        }

        public void add(Wing wing, JsonObject model) {
            wings.put(wing, register(wing.name(), model));
        }

        private String register(String part, JsonObject model) {
            var path = ("equipment/" + key.slot + "/" + part).toLowerCase(Locale.ROOT);
            items.computeIfAbsent(path, ignored -> new TreeMap<>()).put(key.asset, model);
            return path;
        }
    }
}
