package io.github.toxicity188.playermodel.model;

import io.github.toxicity188.playermodel.skin.SkinLayer;
import org.jetbrains.annotations.NotNull;

/**
 * BetterModel steve.bbmodel pivots, in model pixels above the feet.
 * All z coordinates are zero. Convert to display space with (-x, y, -z) / 16.
 *
 * @since 1.0.0
 */
public enum PlayerLimb {
    /**
     * Head.
     *
     * @since 1.0.0
     */
    HEAD(0, 22.5, SkinLayer.HAT),
    /**
     * Chest.
     *
     * @since 1.0.0
     */
    CHEST(0, 18.75, SkinLayer.JACKET),
    /**
     * Waist.
     *
     * @since 1.0.0
     */
    WAIST(0, 15, SkinLayer.JACKET),
    /**
     * Hip.
     *
     * @since 1.0.0
     */
    HIP(0, 11.25, SkinLayer.JACKET),
    /**
     * Left arm.
     *
     * @since 1.0.0
     */
    LEFT_ARM(-5, 22, SkinLayer.LEFT_SLEEVE),
    /**
     * Right arm.
     *
     * @since 1.0.0
     */
    RIGHT_ARM(5, 22, SkinLayer.RIGHT_SLEEVE),
    /**
     * Left forearm.
     *
     * @since 1.0.0
     */
    LEFT_FOREARM(-5, 16.5, SkinLayer.LEFT_SLEEVE),
    /**
     * Right forearm.
     *
     * @since 1.0.0
     */
    RIGHT_FOREARM(5, 16.5, SkinLayer.RIGHT_SLEEVE),
    /**
     * Left leg.
     *
     * @since 1.0.0
     */
    LEFT_LEG(-1.875, 11.25, SkinLayer.LEFT_PANTS),
    /**
     * Right leg.
     *
     * @since 1.0.0
     */
    RIGHT_LEG(1.875, 11.25, SkinLayer.RIGHT_PANTS),
    /**
     * Left foreleg.
     *
     * @since 1.0.0
     */
    LEFT_FORELEG(-1.875, 5.625, SkinLayer.LEFT_PANTS),
    /**
     * Right foreleg.
     *
     * @since 1.0.0
     */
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
     *
     * @return lateral pivot in Blockbench coordinates
     * @since 1.0.0
     */
    public double x() {
        return x;
    }

    /**
     * Locates the vertical joint.
     *
     * @return vertical pivot in Blockbench coordinates
     * @since 1.0.0
     */
    public double y() {
        return y;
    }

    /**
     * Identifies the outer skin layer.
     *
     * @return corresponding overlay switch
     * @since 1.0.0
     */
    public @NotNull SkinLayer layer() {
        return layer;
    }
}
