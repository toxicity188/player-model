/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.vanilla;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static io.github.toxicity188.playermodel.pack.PackBuilder.object;

final class ArmorPreset {
    private ArmorPreset() {}

    // Keep integral coordinates integral. Model paths hash the exact serialized numbers.
    private record Point(Number x, Number y, Number z) {
        List<Number> coordinates() {
            return List.of(x, y, z);
        }
    }

    private record UV(int u, Number v, int endU, Number endV) {
        UV mirror() {
            return new UV(endU, v, u, endV);
        }

        JsonObject face() {
            return object("uv", List.of(u, v, endU, endV), "texture", "#0", "tintindex", 0);
        }
    }

    private record Faces(
        UV north,
        UV east,
        UV south,
        UV west,
        @Nullable UV up,
        @Nullable UV down
    ) {
        Faces mirror() {
            return new Faces(
                north.mirror(),
                west.mirror(),
                south.mirror(),
                east.mirror(),
                up == null ? null : up.mirror(),
                down == null ? null : down.mirror()
            );
        }

        JsonObject element(Point from, Point to, Point origin) {
            var faces = object("north", north.face(), "east", east.face(), "south", south.face(), "west", west.face());
            if (up != null) faces.add("up", up.face());
            if (down != null) faces.add("down", down.face());
            var rotation = object("angle", 0, "axis", "y", "origin", origin.coordinates());
            return object("from", from.coordinates(), "to", to.coordinates(), "rotation", rotation, "faces", faces);
        }
    }

    static JsonArray geometry(PlayerLimb limb, EquipmentSlot slot) {
        return switch (limb) {
            case HEAD -> helmet();
            case CHEST -> torso(limb, 6.79688, 13.35938, 10, 13);
            case WAIST -> torso(limb, 3.98438, 10.54688, 13, 16);
            case HIP -> torso(limb, 6.75, 12.5625, 13.5, 16);
            case LEFT_ARM, RIGHT_ARM -> arm(limb == PlayerLimb.LEFT_ARM);
            case LEFT_LEG, RIGHT_LEG -> leg(limb == PlayerLimb.LEFT_LEG);
            // ArmorModel's #1 leggings and #0 boots each bind their own texture at #0.
            case LEFT_FORELEG, RIGHT_FORELEG -> foreleg(limb == PlayerLimb.LEFT_FORELEG, slot == EquipmentSlot.FEET);
            case LEFT_FOREARM, RIGHT_FOREARM -> throw new IllegalArgumentException("No vanilla armor for " + limb);
        };
    }

    private static JsonArray pair(
        Point min,
        Point max,
        Point outerOrigin,
        Point innerOrigin,
        Faces outer,
        Faces inner,
        boolean innerFirst
    ) {
        var outside = outer.element(min, max, outerOrigin);
        var inside = inner.element(max, min, innerOrigin);
        var elements = new JsonArray();
        elements.add(innerFirst ? inside : outside);
        elements.add(innerFirst ? outside : inside);
        return elements;
    }

    private static JsonArray helmet() {
        return pair(
            new Point(3.3125, 6.5625, 3.3125),
            new Point(12.6875, 15.9375, 12.6875),
            new Point(5.1875, 9.375, 5.1875),
            new Point(13.625, 17.8125, 13.625),
            new Faces(new UV(2, 4, 4, 8), new UV(0, 4, 2, 8), new UV(6, 4, 8, 8), new UV(4, 4, 6, 8), new UV(4, 4, 2, 0), null),
            new Faces(new UV(6, 8, 8, 4), new UV(4, 8, 6, 4), new UV(2, 8, 4, 4), new UV(0, 8, 2, 4), null, new UV(2, 4, 4, 0)),
            false
        );
    }

    private static JsonArray torso(PlayerLimb limb, double bottom, double top, Number v, int endV) {
        double inset = limb == PlayerLimb.HIP ? 0.375 : 0;
        return pair(
            new Point(3.3125 + inset, bottom, 5.1875 + inset),
            new Point(12.6875 - inset, top, 10.8125 - inset),
            new Point(4.25 + inset, bottom, 6.125 + inset),
            new Point(13.625 - inset, top, 11.75 - inset),
            new Faces(new UV(5, v, 7, endV), new UV(4, v, 5, endV), new UV(8, v, 10, endV), new UV(7, v, 8, endV), null, null),
            new Faces(new UV(8, endV, 10, v), new UV(4, endV, 5, v), new UV(5, endV, 7, v), new UV(7, endV, 8, v), null, null),
            limb != PlayerLimb.CHEST
        );
    }

    private static JsonArray arm(boolean left) {
        var origin = left ? new Point(8, 0, 8) : new Point(8.3125, 0.8125, 7.9375);
        var outer = new Faces(
            new UV(14, 10, 13, 16),
            new UV(10, 10, 11, 16),
            new UV(12, 10, 11, 16),
            new UV(12, 10, 13, 16),
            new UV(12, 10, 11, 8),
            null
        );
        var inner = new Faces(
            new UV(13, 16, 14, 10),
            new UV(12, 16, 13, 10),
            new UV(11, 16, 12, 10),
            new UV(10, 16, 11, 10),
            null,
            new UV(11, 10, 12, 8)
        );
        return pair(
            left ? new Point(5.1875, -3.28125, 5.1875) : new Point(5.5, -2.46875, 5.125),
            left ? new Point(10.8125, 9.84375, 10.8125) : new Point(11.125, 10.65625, 10.75),
            origin,
            origin,
            left ? outer.mirror() : outer,
            left ? inner.mirror() : inner,
            false
        );
    }

    private static JsonArray leg(boolean left) {
        var origin = new Point(8, -0.25, 8);
        var outer = legFaces(10, 12.25, new UV(2, 10, 1, 8), null);
        // The original right thigh's inner faces extend below the outer UV strip.
        var inner = innerLegFaces(left ? 12.25 : 14.5, 10, null, new UV(1, 10, 2, 8));
        return pair(
            new Point(5.65625, 3.73438, 5.65625),
            new Point(10.34375, 8.42188, 10.34375),
            origin,
            origin,
            left ? outer.mirror() : outer,
            left ? inner.mirror() : inner,
            left
        );
    }

    private static JsonArray foreleg(boolean left, boolean boots) {
        var outer = boots ? legFaces(13, 16, null, new UV(3, 8, 2, 10)) : legFaces(12.25, 14.5, null, null);
        var inner = boots ? innerLegFaces(16, 13, new UV(2, 8, 3, 10), null) : innerLegFaces(14.5, 12.25, null, null);
        var origin = new Point(8, 0.1, 8);
        return pair(
            boots ? new Point(5.1875, 1.38906, 5.1875) : new Point(5.65625, 4.67031, 5.65625),
            boots ? new Point(10.8125, 7.95156, 10.8125) : new Point(10.34375, 9.35781, 10.34375),
            left ? origin : new Point(8, 0.1, boots ? 6.125 : 6.59375),
            left ? origin : new Point(8, 0.1, boots ? 11.75 : 11.28125),
            left ? outer.mirror() : outer,
            left ? inner.mirror() : inner,
            boots || !left
        );
    }

    private static Faces legFaces(Number v, Number endV, @Nullable UV up, @Nullable UV down) {
        return new Faces(new UV(1, v, 2, endV), new UV(0, v, 1, endV), new UV(3, v, 4, endV), new UV(2, v, 3, endV), up, down);
    }

    private static Faces innerLegFaces(Number v, Number endV, @Nullable UV up, @Nullable UV down) {
        return new Faces(new UV(3, v, 4, endV), new UV(2, v, 3, endV), new UV(1, v, 2, endV), new UV(0, v, 1, endV), up, down);
    }
}
