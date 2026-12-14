import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import io.github.toxicity188.playermodel.skin.SkinType;
import io.github.toxicity188.playermodel.vanilla.VanillaAssets;

import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;

public final class Consumer {
    public static void main(String[] args) {
        var model = PlayerModel.builder()
            .namespace("consumer")
            .targetVersion("26.4")
            .equipmentDirectory(Path.of(args[0]))
            .build();
        var head = model.skin(new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB), SkinType.SLIM)
            .part(PlayerLimb.HEAD);
        if (head == null || head.colors().size() != 768) throw new AssertionError("Incorrect head");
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
        var armor = PlayerModel.builder().vanillaAssets(assets).build();
        var leggings = armor.equipment(EquipmentData.builder().asset(ResourceKey.parse("test:suit")).slot(EquipmentSlot.LEGS).build());
        if (leggings.parts().size() != 5) throw new AssertionError("Incomplete leggings");
        if (args.length == 2) {
            var full = PlayerModel.builder().vanillaAssets(VanillaAssets.download("26.4", Path.of(args[1]))).build();
            System.out.println("Verified client resources=" + full.resources().size());
        }
    }
}
