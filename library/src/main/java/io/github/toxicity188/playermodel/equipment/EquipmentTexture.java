/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.equipment;

import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;

/**
 * One ordered layer of PNG bindings with an optional default dye.
 *
 * @param images PNGs by numbered binding
 * @param dye default RGB tint, or null for an untinted layer
 * @hidden
 */
@ApiStatus.Internal
public record EquipmentTexture(
    Map<Integer, Png> images,
    @Nullable Integer dye
) {
    /**
     * Wraps PNG arrays owned by the compiler. The arrays must remain unchanged during compilation.
     *
     * @param images PNG bytes by numbered binding
     * @param dye optional default RGB
     * @return a layer with content-based image equality
     */
    public static EquipmentTexture of(Map<Integer, byte[]> images, @Nullable Integer dye) {
        var bindings = new TreeMap<Integer, Png>();
        images.forEach((index, bytes) -> bindings.put(index, new Png(bytes)));
        return new EquipmentTexture(bindings, dye);
    }

    // Inputs are already owned by the compiler. Hash once, compare bytes on collisions.
    static final class Png {
        final byte[] bytes;
        private final int hash;

        Png(byte[] bytes) {
            this.bytes = bytes;
            hash = Arrays.hashCode(bytes);
        }

        @Override
        public boolean equals(Object other) {
            return this == other || other instanceof Png png && Arrays.equals(bytes, png.bytes);
        }

        @Override
        public int hashCode() {
            return hash;
        }
    }
}
