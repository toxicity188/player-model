/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.model;

import org.jetbrains.annotations.NotNull;

/**
 * Minecraft item display contexts for {@link RotationMode#LEGACY} group rotations.
 *
 * @since 1.0.0
 */
public enum DisplayContext {
    /** The client bypasses model transforms. This context cannot be selected. */
    NONE("none"),
    /** Left hand in third person. */
    THIRD_PERSON_LEFT_HAND("thirdperson_lefthand"),
    /** Right hand in third person. */
    THIRD_PERSON_RIGHT_HAND("thirdperson_righthand"),
    /** Left hand in first person. */
    FIRST_PERSON_LEFT_HAND("firstperson_lefthand"),
    /** Right hand in first person. */
    FIRST_PERSON_RIGHT_HAND("firstperson_righthand"),
    /** Worn on the head. */
    HEAD("head"),
    /** Inventory and other user interfaces. */
    GUI("gui"),
    /** Dropped item. */
    GROUND("ground"),
    /** Item frame or fixed item display. */
    FIXED("fixed"),
    /** Shelf block, available since Minecraft 1.21.9. */
    ON_SHELF("on_shelf");

    private final String key;

    DisplayContext(String key) {
        this.key = key;
    }

    /**
     * Identifies this context in Minecraft model JSON.
     *
     * @return the serialized context name
     * @since 1.0.0
     */
    public @NotNull String key() {
        return key;
    }

    /**
     * Identifies contexts where the client mirrors the Y and Z rotation angles.
     *
     * @return true for either left-hand context
     * @since 1.0.0
     */
    public boolean leftHand() {
        return this == FIRST_PERSON_LEFT_HAND || this == THIRD_PERSON_LEFT_HAND;
    }
}
