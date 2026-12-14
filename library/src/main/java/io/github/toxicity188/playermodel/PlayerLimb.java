package io.github.toxicity188.playermodel;

import org.jetbrains.annotations.NotNull;

/**
 * BetterModel steve.bbmodel pivots, in model pixels above the feet.
 * All z coordinates are zero. Convert to display space with (-x, y, -z) / 16.
 * @since 1.0.0
 */
public enum PlayerLimb {
    /** Head. */
    HEAD(0, 22.5, SkinLayer.HAT),
    /** Chest. */
    CHEST(0, 18.75, SkinLayer.JACKET),
    /** Waist. */
    WAIST(0, 15, SkinLayer.JACKET),
    /** Hip. */
    HIP(0, 11.25, SkinLayer.JACKET),
    /** Left arm. */
    LEFT_ARM(-5, 22, SkinLayer.LEFT_SLEEVE),
    /** Right arm. */
    RIGHT_ARM(5, 22, SkinLayer.RIGHT_SLEEVE),
    /** Left forearm. */
    LEFT_FOREARM(-5, 16.5, SkinLayer.LEFT_SLEEVE),
    /** Right forearm. */
    RIGHT_FOREARM(5, 16.5, SkinLayer.RIGHT_SLEEVE),
    /** Left leg. */
    LEFT_LEG(-1.875, 11.25, SkinLayer.LEFT_PANTS),
    /** Right leg. */
    RIGHT_LEG(1.875, 11.25, SkinLayer.RIGHT_PANTS),
    /** Left foreleg. */
    LEFT_FORELEG(-1.875, 5.625, SkinLayer.LEFT_PANTS),
    /** Right foreleg. */
    RIGHT_FORELEG(1.875, 5.625, SkinLayer.RIGHT_PANTS);

    private final double x;
    private final double y;
    private final SkinLayer layer;

    PlayerLimb(double x, double y, SkinLayer layer) {
        this.x = x;
        this.y = y;
        this.layer = layer;
    }

    /**
     * Locates the horizontal joint.
     * @return lateral pivot in Blockbench coordinates
     * @since 1.0.0
     */
    public double x() {
        return x;
    }

    /**
     * Locates the vertical joint.
     * @return vertical pivot in Blockbench coordinates
     * @since 1.0.0
     */
    public double y() {
        return y;
    }

    /**
     * Identifies the outer skin layer.
     * @return corresponding overlay switch
     * @since 1.0.0
     */
    public @NotNull SkinLayer layer() {
        return layer;
    }
}
