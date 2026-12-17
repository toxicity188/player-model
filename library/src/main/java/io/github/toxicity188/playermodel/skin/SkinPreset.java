/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.skin;

import io.github.toxicity188.playermodel.model.PlayerLimb;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

record SkinPreset(
    int width,
    int height,
    int depth,
    int offset,
    UV base,
    @Nullable UV overlay
) {
    /** Width, height and depth of the head in skin pixels. */
    private static final int HEAD_SIZE = 8;
    /** Height of a complete torso, arm or leg strip before splitting it at joints. */
    private static final int STRIP_HEIGHT = 12;
    /** Height of one of the three torso segments in skin pixels. */
    private static final int TORSO_HEIGHT = STRIP_HEIGHT / 3;
    /** Height of either side of an elbow or knee in skin pixels. */
    private static final int SEGMENT_HEIGHT = STRIP_HEIGHT / 2;
    /** Width of a classic arm or leg face, also used when mirroring legacy skins. */
    static final int LIMB_WIDTH = 4;

    /** Base UV origin of the right arm, also present on legacy skins. */
    static final UV RIGHT_ARM_UV = new UV(40, 16);
    /** Base UV origin of the left arm in the extended skin atlas. */
    static final UV LEFT_ARM_UV = new UV(32, 48);
    /** Base UV origin of the right leg, also present on legacy skins. */
    static final UV RIGHT_LEG_UV = new UV(0, 16);
    /** Base UV origin of the left leg in the extended skin atlas. */
    static final UV LEFT_LEG_UV = new UV(16, 48);
    /** Cape dimensions and texture origin in pixels. The cape has no overlay. */
    static final SkinPreset CAPE = new SkinPreset(10, 16, 1, 0, new UV(0, 0), null);

    // DynamicUV face order determines the custom model data indices.
    enum Face {
        NORTH,
        SOUTH,
        EAST,
        WEST,
        UP,
        DOWN
    }

    record UV(int u, int v) {}

    static SkinPreset of(PlayerLimb limb, SkinType type) {
        int armWidth = type == SkinType.SLIM ? 3 : LIMB_WIDTH;
        return switch (limb) {
            case HEAD -> new SkinPreset(HEAD_SIZE, HEAD_SIZE, HEAD_SIZE, 0, new UV(0, 0), new UV(32, 0));
            case CHEST -> torso(0);
            case WAIST -> torso(TORSO_HEIGHT);
            case HIP -> torso(2 * TORSO_HEIGHT);
            case LEFT_ARM, LEFT_FOREARM -> segment(armWidth, limb == PlayerLimb.LEFT_ARM, LEFT_ARM_UV, new UV(48, 48));
            case RIGHT_ARM, RIGHT_FOREARM -> segment(armWidth, limb == PlayerLimb.RIGHT_ARM, RIGHT_ARM_UV, new UV(40, 32));
            case LEFT_LEG, LEFT_FORELEG -> segment(LIMB_WIDTH, limb == PlayerLimb.LEFT_LEG, LEFT_LEG_UV, new UV(0, 48));
            case RIGHT_LEG, RIGHT_FORELEG -> segment(LIMB_WIDTH, limb == PlayerLimb.RIGHT_LEG, RIGHT_LEG_UV, new UV(0, 32));
        };
    }

    private static SkinPreset torso(int offset) {
        return new SkinPreset(8, TORSO_HEIGHT, 4, offset, new UV(16, 16), new UV(16, 32));
    }

    private static SkinPreset segment(int width, boolean upper, UV base, UV overlay) {
        return new SkinPreset(width, SEGMENT_HEIGHT, 4, upper ? 0 : SEGMENT_HEIGHT, base, overlay);
    }

    EnumMap<Face, UV> faces(boolean outer) {
        var outerOrigin = overlay;
        if (outerOrigin == null) {
            return new EnumMap<>(Map.of(
                Face.NORTH, new UV(12, 1),
                Face.SOUTH, new UV(1, 1),
                Face.EAST, new UV(11, 1),
                Face.WEST, new UV(0, 1),
                Face.UP, new UV(1, 0),
                Face.DOWN, new UV(11, 0)
            ));
        }
        var origin = outer ? outerOrigin : base;
        int u = origin.u + depth;
        int v = origin.v + depth + offset;
        var faces = new EnumMap<Face, UV>(Face.class);
        faces.put(Face.NORTH, new UV(u, v));
        faces.put(Face.SOUTH, new UV(u + width + depth, v));
        faces.put(Face.EAST, new UV(origin.u, v));
        faces.put(Face.WEST, new UV(u + width, v));
        // Only the head and the ends of a segmented twelve-pixel strip have caps.
        if (offset == 0) faces.put(Face.UP, new UV(u, origin.v));
        if (height == HEAD_SIZE || offset + height == STRIP_HEIGHT) faces.put(Face.DOWN, new UV(u + width, origin.v));
        return faces;
    }
}
