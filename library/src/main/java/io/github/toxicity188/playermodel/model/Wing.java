/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.model;

/**
 * Wing attachments in anatomical order. Apply a scale of 0.9375.
 * Place each pivot at (±4.6875, 22.5, -1.875) / 16 in display space, positive on the left.
 * Resting rotation is Rz(±15 degrees) Rx(15 degrees) with the same sign convention.
 *
 * @since 1.0.0
 */
public enum Wing {
    /**
     * Left.
     *
     * @since 1.0.0
     */
    LEFT,
    /**
     * Right.
     *
     * @since 1.0.0
     */
    RIGHT
}
