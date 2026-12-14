package io.github.toxicity188.playermodel;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Immutable display data, ordered by the corresponding enum.
 * @param parts limb models with geometry
 * @param wings separate static wing models
 * @since 1.0.0
 */
public record CompiledParts(@NotNull Map<PlayerLimb, ModelData> parts, @NotNull Map<Wing, ModelData> wings) {
    /** Explicitly empty equipment, for clearing a slot. */
    public static final CompiledParts EMPTY = new CompiledParts(Map.of(), Map.of());

    /** Snapshots both input maps. */
    public CompiledParts {
        parts = copy(PlayerLimb.class, parts);
        wings = copy(Wing.class, wings);
    }

    private static <K extends Enum<K>> Map<K, ModelData> copy(Class<K> type, Map<K, ModelData> source) {
        var result = new EnumMap<K, ModelData>(type);
        result.putAll(Map.copyOf(source));
        return Collections.unmodifiableMap(result);
    }

    /**
     * Looks up a single limb.
     * @param limb anatomical limb
     * @return display data or null for an absent limb
     * @since 1.0.0
     */
    public @Nullable ModelData part(@NotNull PlayerLimb limb) {
        return parts.get(limb);
    }
}
