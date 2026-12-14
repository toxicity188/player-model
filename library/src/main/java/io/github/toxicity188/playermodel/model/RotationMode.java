/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.model;

/**
 * Selects how Blockbench cube rotations are written to item models.
 *
 * @since 1.0.0
 */
public enum RotationMode {
    /** Share a display rotation and use single-axis element angles supported by 1.21.4. */
    LEGACY,
    /** Write X, Y and Z element angles directly. Requires a client with 1.21.11 multi-axis support. */
    FREE
}
