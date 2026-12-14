/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.model;

import io.github.toxicity188.playermodel.pack.ResourceKey;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.List;
import java.util.Objects;

/**
 * Replaces an item model and all four custom model data lists, including empty lists.
 * Equipment uses string 0 for the asset, string 1 for the optional trim pattern,
 * and string 2 for an optional texture variant. String 1 is empty for a variant without trim.
 * Color 0 holds the primary dye, colors 1 through 8 hold trim shades and later colors
 * hold additional layer dyes. Unused dye and trim colors default to white.
 * Skin colors list base pixels before overlays. Overlay indices start at zero in
 * either floats (0, 1 or 2) or flags, independently of the base pixel count.
 * A cape has only 372 RGB colors in north, south, east, west, up, down order.
 *
 * @param itemModel item definition identifier
 * @param strings equipment asset, optional trim pattern and optional texture variant
 * @param colors skin pixels or dye followed by eight trim colors and optional extra layer defaults
 * @param floats skin overlay alpha levels in pixel order
 * @param flags optional binary overlay visibility in pixel order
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
        if ((value & ~0xFFFFFF) != 0) throw new IllegalArgumentException("Expected 24-bit RGB, got " + value);
    }
}
