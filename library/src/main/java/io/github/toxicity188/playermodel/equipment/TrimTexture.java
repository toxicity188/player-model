/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.equipment;

import io.github.toxicity188.playermodel.internal.AssetReader;
import org.jetbrains.annotations.ApiStatus;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static io.github.toxicity188.playermodel.internal.CustomModelDataLayout.RGB_MASK;
import static io.github.toxicity188.playermodel.internal.CustomModelDataLayout.TRIM_COLORS;

/**
 * Alpha masks for one texture binding, indexed by shade in source palette order.
 *
 * @param masks nonempty masks by one-based shade index
 * @hidden
 */
@ApiStatus.Internal
public record TrimTexture(Map<Integer, EquipmentTexture.Png> masks) {
    /** Maximum pixel length of either axis before allocating per-shade masks. */
    private static final int MAX_MASK_SIZE = 512;
    /** Width of one shade band in the sum of three unsigned 8-bit color channels. */
    private static final int SHADE_STEP = 3 * 256 / TRIM_COLORS;
    /** Multiplier that copies one grayscale sample into the red, green and blue bytes. */
    private static final int GRAYSCALE_TO_RGB = 0x010101;
    /** White mask pixels receive their final color from the selected trim palette. */
    private static final int MASK_COLOR = 0xFFFFFF;

    public static int rgb(BufferedImage image, int x, int y) {
        if (image.getColorModel().getNumColorComponents() == 1) {
            return image.getRaster().getSample(x, y, 0) * GRAYSCALE_TO_RGB;
        }
        return image.getRGB(x, y) & RGB_MASK;
    }

    public static TrimTexture split(BufferedImage image, List<Integer> shades) {
        int width = image.getWidth();
        int height = image.getHeight();
        if (width > MAX_MASK_SIZE || height > MAX_MASK_SIZE) throw new IllegalArgumentException("Oversized trim mask");
        var images = new TreeMap<Integer, BufferedImage>();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int alpha = image.getRGB(x, y) >>> 24;
                if (alpha == 0) continue;
                int color = rgb(image, x, y);
                int shade = shades.isEmpty()
                    ? TRIM_COLORS - ((color >> 16) + (color >> 8 & 255) + (color & 255)) / SHADE_STEP
                    : shades.indexOf(color) + 1;
                if (shade == 0) throw new IllegalArgumentException("Unmapped trim shade " + Integer.toHexString(color));
                images.computeIfAbsent(shade, ignored -> new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB))
                    .setRGB(x, y, alpha << 24 | MASK_COLOR);
            }
        }
        var result = new TreeMap<Integer, EquipmentTexture.Png>();
        images.forEach((shade, mask) -> result.put(shade, new EquipmentTexture.Png(AssetReader.encodePng(mask))));
        return new TrimTexture(result);
    }
}
