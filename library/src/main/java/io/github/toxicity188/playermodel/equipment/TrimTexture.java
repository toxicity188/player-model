/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.equipment;

import io.github.toxicity188.playermodel.internal.Inputs;
import org.jetbrains.annotations.ApiStatus;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Alpha masks for one texture binding, indexed by shade in source palette order.
 *
 * @param masks nonempty masks by one-based shade index
 * @hidden
 */
@ApiStatus.Internal
public record TrimTexture(Map<Integer, Texture.Png> masks) {
    public static int rgb(BufferedImage image, int x, int y) {
        if (image.getColorModel().getNumColorComponents() == 1) {
            return image.getRaster().getSample(x, y, 0) * 0x010101;
        }
        return image.getRGB(x, y) & 0xFFFFFF;
    }

    public static TrimTexture split(BufferedImage image, List<Integer> shades) {
        int width = image.getWidth();
        int height = image.getHeight();
        if (width > 512 || height > 512) throw new IllegalArgumentException("Oversized trim mask");
        var images = new TreeMap<Integer, BufferedImage>();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int alpha = image.getRGB(x, y) >>> 24;
                if (alpha == 0) continue;
                int color = rgb(image, x, y);
                int shade = shades.isEmpty() ? 8 - ((color >> 16) + (color >> 8 & 255) + (color & 255)) / 96
                    : shades.indexOf(color) + 1;
                if (shade == 0) throw new IllegalArgumentException("Unmapped trim shade " + Integer.toHexString(color));
                images.computeIfAbsent(shade, ignored -> new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB))
                    .setRGB(x, y, alpha << 24 | 0xFFFFFF);
            }
        }
        var result = new TreeMap<Integer, Texture.Png>();
        images.forEach((shade, mask) -> result.put(shade, new Texture.Png(Inputs.png(mask))));
        return new TrimTexture(result);
    }
}
