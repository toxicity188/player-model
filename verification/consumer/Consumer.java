import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import io.github.toxicity188.playermodel.skin.SkinType;
import io.github.toxicity188.playermodel.vanilla.VanillaAssets;

import java.awt.image.BufferedImage;
import java.nio.file.Path;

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
        if (args.length == 2) {
            var assets = VanillaAssets.download("26.4", Path.of(args[1]));
            var full = PlayerModel.builder().vanillaAssets(assets).build();
            System.out.println("Verified client resources=" + full.resources().size());
        }
    }
}
