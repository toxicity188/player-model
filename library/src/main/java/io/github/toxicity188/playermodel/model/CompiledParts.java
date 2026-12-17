/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.model;

import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.internal.CustomModelDataLayout;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable limb items and separate wing attachments from one compiled pack.
 * Cache individual skin and equipment results and compose them again after a change.
 *
 * @since 1.0.0
 */
public final class CompiledParts {
    /**
     * No visible parts. Use this to omit a layer.
     *
     * @since 1.0.0
     */
    public static final CompiledParts EMPTY = new CompiledParts(Map.of(), null, Map.of(), Map.of());

    private final Map<PlayerLimb, CustomModelDataLayout> layouts;
    private final EquipmentSlot slot;
    private final boolean composite;
    private final Map<PlayerLimb, ModelData> parts;
    private final Map<Wing, ModelData> wings;

    /**
     * Creates a single layer from a compiled layout.
     *
     * @param layouts immutable layout shared within a build
     * @param slot equipment slot, or null for skin
     * @param parts limb values
     * @param wings wing values
     * @hidden
     */
    @ApiStatus.Internal
    public CompiledParts(
        Map<PlayerLimb, CustomModelDataLayout> layouts,
        @Nullable EquipmentSlot slot,
        Map<PlayerLimb, ModelData> parts,
        Map<Wing, ModelData> wings
    ) {
        this(layouts, slot, parts, wings, false);
    }

    private CompiledParts(
        Map<PlayerLimb, CustomModelDataLayout> layouts,
        @Nullable EquipmentSlot slot,
        Map<PlayerLimb, ModelData> parts,
        Map<Wing, ModelData> wings,
        boolean composite
    ) {
        this.composite = composite;
        this.layouts = layouts;
        this.slot = slot;
        this.parts = parts.isEmpty() ? Map.of() : Collections.unmodifiableMap(new EnumMap<>(parts));
        this.wings = wings.isEmpty() ? Map.of() : Collections.unmodifiableMap(new EnumMap<>(wings));
    }

    /**
     * Combines at most one encoded skin and one selection per slot, in any order.
     * Omit a layer to hide it. This reads no images and reuses unchanged limb items.
     *
     * @param layers individual skin or equipment results from the same build, or {@link #EMPTY}
     * @return one item per visible limb and independent wing items
     * @throws IllegalArgumentException for duplicate layers, mixed builds or nested composites
     * @since 2.0.0
     */
    public static @NotNull CompiledParts compose(@NotNull CompiledParts... layers) {
        CompiledParts skin = EMPTY;
        CompiledParts first = EMPTY;
        var armor = new EnumMap<EquipmentSlot, CompiledParts>(EquipmentSlot.class);
        for (var layer : layers) {
            if (layer == EMPTY) continue;
            if (layer.composite) throw new IllegalArgumentException("Expected individual layers");
            if (first == EMPTY) first = layer;
            if (layer.layouts != first.layouts) throw new IllegalArgumentException("Different PlayerModel builds");
            if (layer.slot == null) {
                if (skin != EMPTY) throw new IllegalArgumentException("Duplicate skin");
                skin = layer;
            } else if (armor.put(layer.slot, layer) != null) {
                throw new IllegalArgumentException("Duplicate equipment slot " + layer.slot);
            }
        }
        if (armor.isEmpty() || skin == EMPTY && armor.size() == 1) return first;
        var result = new EnumMap<PlayerLimb, ModelData>(PlayerLimb.class);
        result.putAll(skin.parts);
        for (var entry : first.layouts.entrySet()) {
            var limb = entry.getKey();
            var layout = entry.getValue();
            var base = skin.part(limb);
            Integer[] colors = null;
            Boolean[] flags = null;
            String[] strings = null;
            int length = 0;
            for (var layer : armor.values()) {
                var part = layer.part(limb);
                if (part == null) continue;
                if (colors == null) {
                    if (base == null) {
                        colors = new Integer[layout.skinColorOffset()];
                        Arrays.fill(colors, CustomModelDataLayout.NEUTRAL_TINT);
                        flags = new Boolean[layout.overlayFlagOffset()];
                        Arrays.fill(flags, false);
                    } else {
                        colors = base.colors().toArray(Integer[]::new);
                        flags = base.flags().toArray(Boolean[]::new);
                    }
                    strings = new String[layout.slots().size() * CustomModelDataLayout.STRINGS_PER_SLOT];
                    Arrays.fill(strings, "");
                }
                var slotLayout = layout.slots().get(layer.slot);
                flags[slotLayout.flagIndex()] = true;
                for (int i = slotLayout.colorOffset(); i < part.colors().size(); i++) colors[i] = part.colors().get(i);
                for (int i = slotLayout.stringOffset(); i < part.strings().size(); i++) strings[i] = part.strings().get(i);
                length = Math.max(length, part.strings().size());
            }
            if (colors != null) {
                result.put(limb, new ModelData(
                    layout.key(),
                    List.of(Arrays.copyOf(strings, length)),
                    List.of(colors),
                    base == null ? List.of() : base.floats(),
                    List.of(flags)
                ));
            }
        }
        return new CompiledParts(first.layouts, null, result, armor.getOrDefault(EquipmentSlot.CHEST, EMPTY).wings, true);
    }

    /**
     * Returns visible limb items in enum order.
     *
     * @return immutable limb map
     * @since 1.0.0
     */
    public @NotNull @Unmodifiable Map<PlayerLimb, ModelData> parts() {
        return parts;
    }

    /**
     * Returns separate wing attachments in enum order.
     *
     * @return immutable wing map
     * @since 1.0.0
     */
    public @NotNull @Unmodifiable Map<Wing, ModelData> wings() {
        return wings;
    }

    /**
     * Looks up a single limb.
     *
     * @param limb anatomical limb
     * @return display data or null for an absent limb
     * @since 1.0.0
     */
    public @Nullable ModelData part(@NotNull PlayerLimb limb) {
        return parts.get(limb);
    }
}
