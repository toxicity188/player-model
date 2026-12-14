package io.github.toxicity188.playermodel.equipment;

import io.github.toxicity188.playermodel.model.ModelData;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * A runtime selection. Omitted dye uses each layer's declared default.
 *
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
     * Validates the selection without looking up compiled assets.
     *
     * @param slot independent display slot
     * @param asset logical equipment identifier
     * @param color unsigned RGB dye or null for layer defaults
     * @param pattern trim pattern or null for no trim
     * @param material palette or null for no trim
     * @throws NullPointerException     if the slot or asset is null
     * @throws IllegalArgumentException for invalid dye or incomplete trim
     * @since 1.0.0
     */
    public EquipmentData {
        Objects.requireNonNull(slot, "slot");
        Objects.requireNonNull(asset, "asset");
        if (color != null) ModelData.checkColor(color);
        if ((pattern == null) != (material == null)) throw new IllegalArgumentException("Incomplete trim");
    }

    /**
     * Starts a new selection.
     *
     * @return a fresh selection builder
     * @since 1.0.0
     */
    @Contract(value = "-> new", pure = true)
    public static @NotNull Builder builder() {
        return new Builder();
    }

    /**
     * Mutable, single-threaded selection builder.
     *
     * @since 1.0.0
     */
    public static final class Builder {
        private @Nullable EquipmentSlot slot;
        private @Nullable ResourceKey asset;
        private @Nullable Integer color;
        private @Nullable ResourceKey pattern;
        private @Nullable ResourceKey material;

        private Builder() {}

        /**
         * Selects a slot.
         *
         * @param value equipment slot
         * @return this builder with the required slot
         * @since 1.0.0
         */
        @Contract(value = "_ -> this", mutates = "this")
        public @NotNull Builder slot(@NotNull EquipmentSlot value) {
            slot = Objects.requireNonNull(value);
            return this;
        }

        /**
         * Selects the asset by logical identity.
         *
         * @param value namespaced asset
         * @return this builder with the required logical key
         * @since 1.0.0
         */
        @Contract(value = "_ -> this", mutates = "this")
        public @NotNull Builder asset(@NotNull ResourceKey value) {
            asset = Objects.requireNonNull(value);
            return this;
        }

        /**
         * Sets the dye for all dyeable layers.
         *
         * @param value unsigned 24-bit RGB
         * @return this builder with an explicit RGB dye
         * @since 1.0.0
         */
        @Contract(value = "_ -> this", mutates = "this")
        public @NotNull Builder color(int value) {
            color = value;
            return this;
        }

        /**
         * Applies an authored trim mask.
         *
         * @param pattern trim key
         * @param material palette key
         * @return this builder with a pattern and palette
         * @since 1.0.0
         */
        @Contract(value = "_, _ -> this", mutates = "this")
        public @NotNull Builder trim(@NotNull ResourceKey pattern, @NotNull ResourceKey material) {
            this.pattern = Objects.requireNonNull(pattern);
            this.material = Objects.requireNonNull(material);
            return this;
        }

        /**
         * Validates the selected equipment.
         *
         * @return an immutable selection
         * @throws NullPointerException     if the slot or asset has not been set
         * @throws IllegalArgumentException if the dye is outside 0 through 0xFFFFFF
         * @since 1.0.0
         */
        @Contract("-> new")
        public @NotNull EquipmentData build() {
            return new EquipmentData(
                Objects.requireNonNull(slot, "slot"),
                Objects.requireNonNull(asset, "asset"),
                color,
                pattern,
                material
            );
        }
    }
}
