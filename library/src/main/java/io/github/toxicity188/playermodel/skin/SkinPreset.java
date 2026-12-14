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
        int armWidth = type == SkinType.SLIM ? 3 : 4;
        return switch (limb) {
            case HEAD -> new SkinPreset(8, 8, 8, 0, new UV(0, 0), new UV(32, 0));
            case CHEST -> torso(0);
            case WAIST -> torso(4);
            case HIP -> torso(8);
            case LEFT_ARM, LEFT_FOREARM -> segment(armWidth, limb == PlayerLimb.LEFT_ARM, new UV(32, 48), new UV(48, 48));
            case RIGHT_ARM, RIGHT_FOREARM -> segment(armWidth, limb == PlayerLimb.RIGHT_ARM, new UV(40, 16), new UV(40, 32));
            case LEFT_LEG, LEFT_FORELEG -> segment(4, limb == PlayerLimb.LEFT_LEG, new UV(16, 48), new UV(0, 48));
            case RIGHT_LEG, RIGHT_FORELEG -> segment(4, limb == PlayerLimb.RIGHT_LEG, new UV(0, 16), new UV(0, 32));
        };
    }

    private static SkinPreset torso(int offset) {
        return new SkinPreset(8, 4, 4, offset, new UV(16, 16), new UV(16, 32));
    }

    private static SkinPreset segment(int width, boolean upper, UV base, UV overlay) {
        return new SkinPreset(width, 6, 4, upper ? 0 : 6, base, overlay);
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
        if (height == 8 || offset + height == 12) faces.put(Face.DOWN, new UV(u + width, origin.v));
        return faces;
    }
}
