/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.equipment;

import com.google.gson.JsonArray;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.model.Wing;
import org.jetbrains.annotations.ApiStatus;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Slot-local geometry and the UV contract of its numbered face bindings.
 *
 * @hidden
 */
@ApiStatus.Internal
public final class EquipmentGeometry {
    public final Map<PlayerLimb, List<Batch>> limbs = new EnumMap<>(PlayerLimb.class);
    public final Map<Wing, List<Batch>> wings = new EnumMap<>(Wing.class);
    public final Map<Integer, UV> bindings = new TreeMap<>();

    /**
     * The coordinate space of one source texture.
     *
     * @param width horizontal UV extent
     * @param height vertical UV extent
     * @hidden
     */
    public record UV(
        double width,
        double height
    ) {}

    /**
     * Elements sharing a display transform. The compiler treats the elements as immutable.
     *
     * @param elements model elements in author order
     * @param rotation display rotation in degrees, or an empty list for identity
     * @param bindings distinct texture indices referenced by the faces, in ascending order
     * @param faceOrder ordered face names per element, since JSON object equality ignores key order
     * @hidden
     */
    public record Batch(
        JsonArray elements,
        List<Double> rotation,
        List<Integer> bindings,
        List<List<String>> faceOrder
    ) {
        /**
         * Collects face bindings once before applying materials.
         *
         * @param elements compiled model elements
         * @param rotation display rotation or an empty list
         */
        public Batch(JsonArray elements, List<Double> rotation) {
            this(elements, rotation, bindings(elements));
        }

        /**
         * Creates a batch with precomputed binding indices.
         *
         * @param elements compiled model elements
         * @param rotation display rotation or an empty list for identity
         * @param bindings sorted texture indices
         */
        public Batch(JsonArray elements, List<Double> rotation, List<Integer> bindings) {
            this(elements, rotation, bindings, elements.asList().stream()
                .map(element -> List.copyOf(element.getAsJsonObject().getAsJsonObject("faces").keySet()))
                .toList());
        }

        private static List<Integer> bindings(JsonArray elements) {
            var indices = new TreeSet<Integer>();
            for (var element : elements) {
                for (var entry : element.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                    var reference = entry.getValue().getAsJsonObject().get("texture").getAsString();
                    indices.add(Integer.parseInt(reference.substring(1)));
                }
            }
            return List.copyOf(indices);
        }

        // Retain the face UVs, element rotations and group transform.
        Batch overlay(int binding) {
            var result = new JsonArray();
            var reference = "#" + binding;
            for (var element : elements) {
                var copy = element.getAsJsonObject().deepCopy();
                var faces = copy.getAsJsonObject("faces");
                faces.entrySet().removeIf(entry -> !entry.getValue().getAsJsonObject().get("texture").getAsString().equals(reference));
                if (faces.isEmpty()) continue;
                for (var entry : faces.entrySet()) {
                    var face = entry.getValue().getAsJsonObject();
                    face.addProperty("texture", "#0");
                    face.addProperty("tintindex", 0);
                }
                result.add(copy);
            }
            return new Batch(result, rotation, List.of(0));
        }
    }
}
