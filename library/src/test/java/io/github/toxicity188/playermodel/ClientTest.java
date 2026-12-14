package io.github.toxicity188.playermodel;

import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.internal.Inputs;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import io.github.toxicity188.playermodel.vanilla.VanillaAssets;
import org.junit.jupiter.api.Test;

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
            var model = PlayerModel.builder().targetVersion(version).vanillaAssets(source).build();
            PlayerModelTest.closed(model);
            var expected = version.equals("1.21.4")
                ? "f652dd7b7b34edaa58218aa38ec2bd531c61ac31a983aa102afb761a7736bb75"
                : "db88098067cf87f1890761f4dbf3cedb22955b6f381a540b8ef87b36a92719a4";
            assertEquals(expected, PlayerModelTest.fingerprint(model));
            for (var slot : EquipmentSlot.values()) {
                var armor = model.equipment(EquipmentData.builder().asset(ResourceKey.parse("leather")).slot(slot)
                    .trim(ResourceKey.parse("sentry"), ResourceKey.parse("gold")).build());
                assertFalse(armor.parts().isEmpty());
                assertFalse(armor.parts().containsKey(PlayerLimb.LEFT_FOREARM));
                assertEquals(-6265536 & 0xFFFFFF, armor.parts().values().iterator().next().colors().getFirst());
            }
            var wings = model.equipment(EquipmentData.builder().asset(ResourceKey.parse("elytra")).slot(EquipmentSlot.CHEST).build());
            assertEquals(2, wings.wings().size());
            assertTrue(wings.parts().isEmpty());
            var faces = model.resources().stream()
                .filter(file -> file.path().contains("/models/"))
                .map(file -> Inputs.json(file.bytes()).getAsJsonArray("elements"))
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
