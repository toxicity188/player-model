/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel;

import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.internal.AssetReader;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import io.github.toxicity188.playermodel.vanilla.VanillaAssets;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.NoSuchAlgorithmException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

class ClientTest {
    @Test
    void officialClientJars() throws NoSuchAlgorithmException {
        var directory = System.getProperty("clientDir", "");
        assumeFalse(directory.isEmpty());
        for (var version : List.of("1.21.4", "26.3", "26.4")) {
            var source = VanillaAssets.fromJar(version, Path.of(directory, version + ".jar"));
            var extracted = source.extract();
            assertTrue(extracted.containsKey("assets/minecraft/equipment/leather.json"));
            assertTrue(extracted.containsKey("assets/minecraft/textures/entity/equipment/wings/elytra.png"));
            assertTrue(extracted.containsKey("assets/minecraft/textures/trims/entity/humanoid/sentry.png"));
            var palette = version.equals("1.21.4") ? "trims/color_palettes/gold" : "palettes/trim/gold";
            assertTrue(extracted.containsKey("assets/minecraft/textures/" + palette + ".png"));
            var builder = PlayerModel.builder().targetVersion(version).vanillaAssets(source);
            var model = builder.omitMinecraftNamespace(false).build();
            PlayerModelTest.closed(model);
            assertTrue(model.resources().stream()
                .filter(file -> file.path().contains("/models/"))
                .map(file -> AssetReader.json(file.bytes()))
                .anyMatch(json -> json.has("elements") && !json.has("textures")));
            var expected = version.equals("1.21.4")
                ? "ba477af432ce34a73a9b28abee58f35fa11f56bf50be35dafbabdd6471e311b7"
                : "902f1f1ef6cfb5aec927538c3033c74a436888be7dc28a5969434dd64a904f8f";
            assertEquals(expected, PlayerModelTest.flatFingerprint(model));
            var compact = builder.omitMinecraftNamespace(true).build();
            PlayerModelTest.closed(compact);
            // Only the Minecraft prefix may change in this pack's JSON. Geometry and PNG paths stay identical.
            assertEquals(model.resources().size(), compact.resources().size());
            for (int i = 0; i < model.resources().size(); i++) {
                var original = model.resources().get(i);
                var shortened = compact.resources().get(i);
                assertEquals(original.path(), shortened.path());
                if (original.path().endsWith(".json")) {
                    var json = new String(original.bytes(), StandardCharsets.UTF_8);
                    assertEquals(json.replace("\"minecraft:", "\""), new String(shortened.bytes(), StandardCharsets.UTF_8), original.path());
                } else {
                    assertArrayEquals(original.bytes(), shortened.bytes(), original.path());
                }
            }
            assertEquals(model.equipmentSlots(), compact.equipmentSlots());
            assertEquals(model.trimPalettes(), compact.trimPalettes());
            var leather = ResourceKey.parse("leather");
            var trimmed = EquipmentData.builder(leather, EquipmentSlot.HEAD)
                .trim(ResourceKey.parse("sentry"), ResourceKey.parse("gold")).build();
            var head = compact.equipment(trimmed).part(PlayerLimb.HEAD);
            assertNotNull(head);
            assertEquals(List.of("leather", "sentry"), head.strings());
            var shortened = builder.obfuscate(true).build();
            PlayerModelTest.closed(shortened);
            assertEquals(compact.resources().size(), shortened.resources().size());
            assertEquals(compact.equipmentSlots(), shortened.equipmentSlots());
            var renamed = shortened.equipment(trimmed).part(PlayerLimb.HEAD);
            assertNotNull(renamed);
            assertEquals(head.strings(), renamed.strings());
            assertEquals(head.colors(), renamed.colors());
            assertNotEquals(head.itemModel(), renamed.itemModel());
            var item = "assets/playermodel/items/" + renamed.itemModel().path() + ".json";
            assertTrue(shortened.resources().stream().anyMatch(file -> file.path().equals(item)));
            for (var slot : EquipmentSlot.values()) {
                var armor = model.equipment(EquipmentData.builder().asset(ResourceKey.parse("leather")).slot(slot)
                    .trim(ResourceKey.parse("sentry"), ResourceKey.parse("gold")).build());
                assertFalse(armor.parts().isEmpty());
                assertFalse(armor.parts().containsKey(PlayerLimb.LEFT_FOREARM));
                assertEquals(-6265536 & 0xFFFFFF, armor.parts().values().iterator().next().colors().get(slot == EquipmentSlot.FEET ? 9 : 0));
            }
            var wings = model.equipment(EquipmentData.builder().asset(ResourceKey.parse("elytra")).slot(EquipmentSlot.CHEST).build());
            assertEquals(2, wings.wings().size());
            assertTrue(wings.parts().isEmpty());
            var faces = PlayerModelTest.resolved(model).values().stream()
                .map(json -> json.getAsJsonArray("elements"))
                .filter(elements -> elements.size() == 2)
                .filter(elements -> elements.get(0).getAsJsonObject().getAsJsonArray("from").get(1).getAsInt() == -13)
                .map(elements -> elements.get(0).getAsJsonObject().getAsJsonObject("faces"))
                .toList();
            assertEquals(2, faces.size());
            for (var wing : faces) {
                assertEquals(0, wing.getAsJsonObject("down").getAsJsonArray("uv").get(1).getAsDouble());
            }
            System.out.println(version + " resources " + model.resources().size());
        }
    }
}
