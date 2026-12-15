/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/** Compares original MCTest PNGs at the fixed gallery camera, excluding the moving sky. */
public final class CapeComparison {
    private static final Path SHOTS = Path.of("verification/mctest/run/mctest/screenshots");

    private static BufferedImage read(String name) throws IOException {
        return ImageIO.read(SHOTS.resolve(name + ".png").toFile());
    }

    private static int[] pixels(String name, int y, int height) throws IOException {
        return read(name).getRGB(525, y, 230, height, null, 0, 230);
    }

    private static int capeEdge(String name) throws IOException {
        var image = read(name);
        for (int x = 849; x >= 665; x--) {
            int rgb = image.getRGB(x, 330);
            int blue = rgb & 255;
            if (blue > (rgb >> 16 & 255) + 35 && blue > (rgb >> 8 & 255) + 10) return x;
        }
        throw new AssertionError("Missing blue cape in " + name);
    }

    private static void compareLimbs() throws IOException {
        var scenes = List.of(
            "classic", "slim", "trim", "aegis_dusk", "rotation_fixed", "reference", "sentry", "overlays",
            "aegis_trim", "dye", "red", "blue", "empty", "rpg", "joint"
        );
        for (var scene : scenes) {
            var baseline = read("paths-" + scene);
            var composite = read(scene + "-front");
            // Skip the moving sky and the rightmost, animated glint sample in the trim gallery.
            int width = scene.equals("trim") ? 800 : 1280;
            if (!Arrays.equals(
                baseline.getRGB(0, 112, width, 558, null, 0, width),
                composite.getRGB(0, 112, width, 558, null, 0, width)
            )) {
                throw new AssertionError("Composite mismatch in " + scene);
            }
        }
        System.out.println(scenes.size() + " matching limb views");
    }

    public static void main(String[] args) throws IOException {
        if (args.length == 1 && args[0].equals("limbs")) {
            compareLimbs();
            return;
        }
        for (var view : List.of("front", "back", "side")) {
            if (!Arrays.equals(pixels("legacy-" + view, 145, 467), pixels("cape-" + view, 145, 467))) {
                throw new AssertionError("Legacy mismatch in " + view);
            }
        }
        int base = capeEdge("cape-side");
        int armor = capeEdge("cape-armored");
        if (Math.abs(armor - base - 16) > 1 || capeEdge("cape-restored") != base || capeEdge("cape-flutter") <= armor) {
            throw new AssertionError("Cape offset or flutter");
        }
        if (Arrays.equals(pixels("pm-cape-changed", 280, 140), pixels("pm-cape-cleared", 280, 140))) {
            throw new AssertionError("Cape removal");
        }
        var slots = List.of("head", "chest", "legs", "feet");
        int[] rows = {170, 300, 460, 550};
        for (int i = 0; i < rows.length; i++) {
            var plain = pixels("pm-plain", rows[i], 25);
            for (var slot : slots) {
                boolean equal = Arrays.equals(plain, pixels("pm-glint-" + slot, rows[i], 25));
                // The shin carries both leggings and boots on the same item.
                boolean affected = slot.equals(slots.get(i)) || i == 3 && slot.equals("legs");
                if (equal == affected) throw new AssertionError("Glint on " + slot + " at " + rows[i]);
            }
        }
        System.out.println("3 matching views, cape shift " + (armor - base) + " px, flutter, removal and per-item glint");
    }
}
