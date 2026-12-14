/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.model;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Immutable display data, ordered by the corresponding enum.
 *
 * @param parts limb models with geometry
 * @param wings separate static wing models
 * @since 1.0.0
 */
public record CompiledParts(
    @NotNull @Unmodifiable Map<PlayerLimb, ModelData> parts,
    @NotNull @Unmodifiable Map<Wing, ModelData> wings
) {
    /**
     * Explicitly empty equipment, for clearing a slot.
     *
     * @since 1.0.0
     */
    public static final CompiledParts EMPTY = new CompiledParts(Map.of(), Map.of());

    /**
     * Copies both maps in enum order. Missing keys denote absent geometry.
     *
     * @param parts limb models to copy
     * @param wings wing models to copy
     * @throws NullPointerException if a map, key or value is null
     * @since 1.0.0
     */
    public CompiledParts {
        parts = copy(PlayerLimb.class, parts);
        wings = copy(Wing.class, wings);
    }

    private static <K extends Enum<K>> Map<K, ModelData> copy(Class<K> type, Map<K, ModelData> source) {
        if (source.isEmpty()) return Map.of();
        var result = new EnumMap<K, ModelData>(type);
        result.putAll(source);
        if (result.containsValue(null)) throw new NullPointerException("Null model data");
        return Collections.unmodifiableMap(result);
    }

    /**
     * Looks up a single limb.
     *
     * @param limb anatomical limb
     * @return display data or null for an absent limb
     * @since 1.0.0
     */
    @Contract(pure = true)
    public @Nullable ModelData part(@NotNull PlayerLimb limb) {
        return parts.get(limb);
    }
}
