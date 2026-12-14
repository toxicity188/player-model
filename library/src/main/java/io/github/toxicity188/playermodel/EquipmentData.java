package io.github.toxicity188.playermodel;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * A runtime selection. Omitted dye uses each layer's declared default.
 * @param slot equipment slot
 * @param asset logical equipment key
 * @param color optional 24-bit dye
 * @param pattern optional trim pattern
 * @param material optional palette, required with a pattern
 * @since 1.0.0
 */
public record EquipmentData(
    @NotNull EquipmentSlot slot,
    @NotNull ResourceKey asset,
    @Nullable Integer color,
    @Nullable ResourceKey pattern,
    @Nullable ResourceKey material
) {
    /**
     * Validates all components.
     * @throws IllegalArgumentException for invalid dye or incomplete trim
     */
    public EquipmentData {
        Objects.requireNonNull(slot, "slot");
        Objects.requireNonNull(asset, "asset");
        if (color != null) ModelData.checkColor(color);
        if ((pattern == null) != (material == null)) throw new IllegalArgumentException("Incomplete trim");
    }

    /**
     * Starts a new selection.
     * @return a fresh selection builder
     * @since 1.0.0
     */
    public static @NotNull Builder builder() {
        return new Builder();
    }

    /** Mutable, single-threaded selection builder. */
    public static final class Builder {
        private EquipmentSlot slot;
        private ResourceKey asset;
        private Integer color;
        private ResourceKey pattern;
        private ResourceKey material;

        private Builder() {}

        /**
         * Selects a slot.
         * @param value equipment slot
         * @return this builder with the required slot
         * @since 1.0.0
         */
        public @NotNull Builder slot(@NotNull EquipmentSlot value) {
            slot = Objects.requireNonNull(value);
            return this;
        }

        /**
         * Selects the asset by logical identity.
         * @param value namespaced asset
         * @return this builder with the required logical key
         * @since 1.0.0
         */
        public @NotNull Builder asset(@NotNull ResourceKey value) {
            asset = Objects.requireNonNull(value);
            return this;
        }

        /**
         * Sets the dye for all dyeable layers.
         * @param value unsigned 24-bit RGB
         * @return this builder with an explicit RGB dye
         * @since 1.0.0
         */
        public @NotNull Builder color(int value) {
            color = value;
            return this;
        }

        /**
         * Applies an authored trim mask.
         * @param pattern trim key
         * @param material palette key
         * @return this builder with a pattern and palette
         * @since 1.0.0
         */
        public @NotNull Builder trim(@NotNull ResourceKey pattern, @NotNull ResourceKey material) {
            this.pattern = Objects.requireNonNull(pattern);
            this.material = Objects.requireNonNull(material);
            return this;
        }

        /**
         * Validates the selected equipment.
         * @return an immutable selection
         * @since 1.0.0
         */
        public @NotNull EquipmentData build() {
            return new EquipmentData(slot, asset, color, pattern, material);
        }
    }
}
