/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

import com.google.gson.FieldNamingPolicy;
import com.google.gson.GsonBuilder;
import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.model.DisplayContext;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.model.RotationMode;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import io.github.toxicity188.playermodel.skin.SkinType;
import io.github.toxicity188.playermodel.vanilla.VanillaAssets;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public final class Consumer {
    public static void main(String[] args) throws IOException {
        var gson = new GsonBuilder().setFieldNamingPolicy(FieldNamingPolicy.UPPER_CAMEL_CASE).create();
        var model = PlayerModel.builder()
            .gson(gson)
            .namespace("consumer")
            .targetVersion("26.4")
            .rotationMode(RotationMode.LEGACY)
            .displayContexts(DisplayContext.FIXED, DisplayContext.HEAD)
            .equipmentDirectory(Path.of(args[0]))
            .build();
        var head = model.skin(new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB), SkinType.SLIM)
            .part(PlayerLimb.HEAD);
        if (head == null || head.colors().size() != 777) throw new AssertionError("Incorrect head");
        var cape = model.cape(new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB));
        if (cape.colors().size() != 372 || !cape.itemModel().namespace().equals("consumer")) {
            throw new AssertionError("Incorrect cape");
        }
        var chest = model.equipment(EquipmentData.builder()
            .slot(EquipmentSlot.CHEST)
            .asset(ResourceKey.of("example", "knight"))
            .color(0xAA3311)
            .build()).part(PlayerLimb.CHEST);
        if (chest == null || chest.colors().getFirst() != 0xAA3311) throw new AssertionError("Dye mismatch");
        if (model.resources().stream().anyMatch(entry -> !entry.path().startsWith("assets/consumer/"))) {
            throw new AssertionError("Unexpected pack path");
        }
        System.out.println(head.itemModel() + " " + chest.itemModel() + " resources=" + model.resources().size());
        var texture = model.resources().stream().filter(entry -> entry.path().endsWith(".png")).findFirst().orElseThrow();
        var definition = """
            {"layers":{"humanoid":[{"texture":"test:suit"}],"humanoid_leggings":[{"texture":"test:suit"}]}}
            """;
        var assets = VanillaAssets.of("26.4", Map.of(
            "assets/test/equipment/suit.json", definition.getBytes(StandardCharsets.UTF_8),
            "assets/test/textures/entity/equipment/humanoid/suit.png", texture.bytes(),
            "assets/test/textures/entity/equipment/humanoid_leggings/suit.png", texture.bytes()
        ));
        var files = assets.extract();
        var layer = files.get("assets/test/textures/entity/equipment/humanoid/suit.png");
        layer.writeTo(OutputStream.nullOutputStream());
        try (var input = layer.openStream()) {
            if (input.readAllBytes().length != layer.size()) throw new AssertionError("Stream size");
        }
        var armor = PlayerModel.builder().gson(gson).vanillaAssets(assets).build();
        var suit = ResourceKey.parse("test:suit");
        if (!armor.equipmentSlots().containsKey(suit)) throw new AssertionError("Missing suit");
        var leggings = armor.findEquipment(EquipmentData.of(suit, EquipmentSlot.LEGS));
        if (leggings == null || leggings.parts().size() != 5) throw new AssertionError("Incomplete leggings");
        var boots = armor.equipment(EquipmentData.of(suit, EquipmentSlot.FEET));
        var shin = PlayerLimb.LEFT_FORELEG;
        var skin = armor.skin(new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB), SkinType.CLASSIC);
        var dressed = CompiledParts.compose(skin, leggings, boots);
        var leg = dressed.part(shin);
        if (leg == null || !leg.itemModel().equals(skin.part(shin).itemModel())
            || !leg.flags().equals(List.of(true, false, true, true))) {
            throw new AssertionError("Missing composite foreleg layers");
        }
        if (args.length == 2) {
            try (var http = HttpClient.newHttpClient()) {
                var client = VanillaAssets.download("26.4", Path.of(args[1]), gson, http);
                var full = PlayerModel.builder().gson(gson).vanillaAssets(client).build();
                System.out.println("Verified client resources=" + full.resources().size());
            }
        }
    }
}
