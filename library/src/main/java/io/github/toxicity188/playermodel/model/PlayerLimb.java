/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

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
    HEAD("ph", 0, 22.5, SkinLayer.HAT),
    /**
     * Chest.
     *
     * @since 1.0.0
     */
    CHEST("pc", 0, 18.75, SkinLayer.JACKET),
    /**
     * Waist.
     *
     * @since 1.0.0
     */
    WAIST("pw", 0, 15, SkinLayer.JACKET),
    /**
     * Hip.
     *
     * @since 1.0.0
     */
    HIP("phip", 0, 11.25, SkinLayer.JACKET),
    /**
     * Left arm.
     *
     * @since 1.0.0
     */
    LEFT_ARM("pla", -5, 22, SkinLayer.LEFT_SLEEVE),
    /**
     * Right arm.
     *
     * @since 1.0.0
     */
    RIGHT_ARM("pra", 5, 22, SkinLayer.RIGHT_SLEEVE),
    /**
     * Left forearm.
     *
     * @since 1.0.0
     */
    LEFT_FOREARM("plfa", -5, 16.5, SkinLayer.LEFT_SLEEVE),
    /**
     * Right forearm.
     *
     * @since 1.0.0
     */
    RIGHT_FOREARM("prfa", 5, 16.5, SkinLayer.RIGHT_SLEEVE),
    /**
     * Left leg.
     *
     * @since 1.0.0
     */
    LEFT_LEG("pll", -1.875, 11.25, SkinLayer.LEFT_PANTS),
    /**
     * Right leg.
     *
     * @since 1.0.0
     */
    RIGHT_LEG("prl", 1.875, 11.25, SkinLayer.RIGHT_PANTS),
    /**
     * Left foreleg.
     *
     * @since 1.0.0
     */
    LEFT_FORELEG("plfl", -1.875, 5.625, SkinLayer.LEFT_PANTS),
    /**
     * Right foreleg.
     *
     * @since 1.0.0
     */
    RIGHT_FORELEG("prfl", 1.875, 5.625, SkinLayer.RIGHT_PANTS);

    private final String tag;
    private final double x;
    private final double y;
    private final SkinLayer layer;

    PlayerLimb(String tag, double x, double y, SkinLayer layer) {
        this.tag = tag;
        this.x = x;
        this.y = y;
        this.layer = layer;
    }

    /**
     * Identifies this joint in a Blockbench group name such as {@code pc_plate}.
     *
     * @return the lowercase BetterModel bone tag without a separator
     * @since 1.0.0
     */
    public @NotNull String tag() {
        return tag;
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
