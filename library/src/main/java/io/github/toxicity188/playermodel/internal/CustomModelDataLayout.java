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
 * @param slots offsets for active equipment slots
 * @param skinColorOffset start of the skin pixel block
 * @hidden
 */
@ApiStatus.Internal
public record CustomModelDataLayout(
    ResourceKey key,
    Map<EquipmentSlot, SlotLayout> slots,
    int skinColorOffset
) {
    /**
     * Flag that enables the skin layer of a limb item.
     * @hidden
     */
    public static final int SKIN = 0;
    /**
     * Flag that selects the slim arm geometry.
     * @hidden
     */
    public static final int SLIM = 1;
    /** Equipment visibility flags follow the two skin flags. */
    private static final int FIRST_SLOT_FLAG = SLIM + 1;
    /**
     * String offset of the trim pattern relative to the slot's asset key.
     * @hidden
     */
    public static final int TRIM_OFFSET = 1;
    /**
     * String offset of the texture variant relative to the slot's asset key.
     * @hidden
     */
    public static final int VARIANT_OFFSET = 2;
    /**
     * Space reserved for the asset, trim pattern and texture variant of one slot.
     * @hidden
     */
    public static final int STRINGS_PER_SLOT = VARIANT_OFFSET + 1;
    /**
     * Palette entries between a slot's first dye and any additional dye colors.
     * @hidden
     */
    public static final int TRIM_COLORS = 8;
    /**
     * White RGB tint leaves the underlying texture colors unchanged.
     * @hidden
     */
    public static final int NEUTRAL_TINT = 0xFFFFFF;
    /**
     * Bits retained from a packed ARGB pixel for a 24-bit CMD color.
     * @hidden
     */
    public static final int RGB_MASK = 0xFFFFFF;

    public int overlayFlagOffset() {
        return FIRST_SLOT_FLAG + slots.size();
    }

    /**
     * Offsets of one equipment selector.
     *
     * @param index local slot number
     * @param colorOffset first dye
     * @hidden
     */
    public record SlotLayout(int index, int colorOffset) {
        /**
         * Locates the visibility condition.
         *
         * @return flag index
         */
        public int flagIndex() {
            return FIRST_SLOT_FLAG + index;
        }

        /**
         * Locates the asset selector.
         *
         * @return string index
         */
        public int stringOffset() {
            return STRINGS_PER_SLOT * index;
        }
    }
}
