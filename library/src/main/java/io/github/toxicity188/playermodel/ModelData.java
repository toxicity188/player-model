package io.github.toxicity188.playermodel;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;

/**
 * Immutable item replacement. Replace all lists, including empty lists.
 * @param itemModel item definition identifier
 * @param strings equipment asset and optional trim pattern
 * @param colors skin pixels or dye followed by eight trim colors and optional extra layer defaults
 * @param floats skin overlay alpha levels in pixel order
 * @param flags optional binary overlay visibility in pixel order
 * @since 1.0.0
 */
public record ModelData(
    @NotNull ResourceKey itemModel,
    @NotNull List<String> strings,
    @NotNull List<Integer> colors,
    @NotNull List<Float> floats,
    @NotNull List<Boolean> flags
) {
    /** Copies lists and rejects non-RGB colors and non-finite floats. */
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

    static void checkColor(int value) {
        if ((value & ~0xFFFFFF) != 0) throw new IllegalArgumentException("Expected 24-bit RGB, got " + value);
    }
}
