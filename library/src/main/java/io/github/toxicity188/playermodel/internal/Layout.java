/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.internal;

import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import org.jetbrains.annotations.ApiStatus;

import java.util.Map;

/**
 * Per-limb offsets shared by the item compiler and the runtime encoder.
 *
 * @param key limb item
 * @param slots active channels
 * @param colors start of the skin pixel block
 * @hidden
 */
@ApiStatus.Internal
public record Layout(ResourceKey key, Map<EquipmentSlot, Channel> slots, int colors) {
    public static final int SKIN = 0;
    public static final int SLIM = 1;

    public int overlays() {
        return 2 + slots.size();
    }

    /**
     * Offsets of one equipment selector.
     *
     * @param index local slot number
     * @param color first dye
     * @hidden
     */
    public record Channel(int index, int color) {
        /**
         * Locates the visibility condition.
         *
         * @return flag index
         */
        public int flag() {
            return 2 + index;
        }

        /**
         * Locates the asset selector.
         *
         * @return string index
         */
        public int string() {
            return 3 * index;
        }
    }
}
