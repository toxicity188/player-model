/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.model;

import io.github.toxicity188.playermodel.internal.CustomModelDataLayout;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.List;
import java.util.Objects;

/**
 * Replaces an item model and all four custom model data lists, including empty lists.
 * Each limb has one composite item. Flag 0 enables skin and flag 1 selects slim arms.
 * For the slots compiled on this limb in HEAD, CHEST, LEGS, FEET order, slot i uses
 * flag 2+i and three strings starting at 3*i (asset, trim, texture). Trailing unused
 * strings may be absent. Each slot reserves a primary dye, eight trim shades and
 * enough additional dyes for its widest definition. Skin colors follow these blocks,
 * base pixels first. Overlay alpha starts at float 0 or after the slot flags in binary mode.
 * Use {@link CompiledParts#compose(CompiledParts...)} to apply the pack-specific offsets.
 * A cape has only 372 RGB colors in north, south, east, west, up, down order.
 *
 * @param itemModel item definition identifier
 * @param strings equipment asset, optional trim pattern and optional texture variant
 * @param colors equipment color blocks followed by skin pixels, or separate attachment colors
 * @param floats skin overlay alpha levels in pixel order
 * @param flags visibility and arm width followed by optional binary overlay visibility
 * @since 1.0.0
 */
public record ModelData(
    @NotNull ResourceKey itemModel,
    @NotNull @Unmodifiable List<String> strings,
    @NotNull @Unmodifiable List<Integer> colors,
    @NotNull @Unmodifiable List<Float> floats,
    @NotNull @Unmodifiable List<Boolean> flags
) {
    /**
     * Copies the lists in encounter order without retaining caller-owned storage.
     *
     * @param itemModel item definition identifier
     * @param strings selection keys
     * @param colors unsigned 24-bit RGB values
     * @param floats finite dispatch values
     * @param flags condition values
     * @throws NullPointerException     if the key, a list or an element is null
     * @throws IllegalArgumentException if a color exceeds the RGB range or a float is non-finite
     * @since 1.0.0
     */
    public ModelData {
        Objects.requireNonNull(itemModel);
        strings = List.copyOf(strings);
        colors = List.copyOf(colors);
        floats = List.copyOf(floats);
        flags = List.copyOf(flags);
        for (int color : colors) checkColor(color);
        for (float value : floats) {
            if (!Float.isFinite(value)) throw new IllegalArgumentException("Non-finite model float");
        }
    }

    /**
     * Validates an RGB component shared by skin and equipment.
     *
     * @param value packed RGB
     * @throws IllegalArgumentException if any high bits are set
     * @hidden
     */
    @ApiStatus.Internal
    public static void checkColor(int value) {
        if ((value & ~CustomModelDataLayout.RGB_MASK) != 0) {
            throw new IllegalArgumentException("Expected 24-bit RGB, got " + value);
        }
    }
}
