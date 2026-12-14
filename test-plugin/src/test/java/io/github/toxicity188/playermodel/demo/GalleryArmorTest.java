package io.github.toxicity188.playermodel.demo;

import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class GalleryArmorTest {
    @Test
    void eachSlotBindsItsOwnSteveJoints() throws IOException {
        var joints = Map.of(
            EquipmentSlot.HEAD, Set.of(PlayerLimb.HEAD),
            EquipmentSlot.CHEST, Set.of(
                PlayerLimb.CHEST,
                PlayerLimb.WAIST,
                PlayerLimb.LEFT_ARM,
                PlayerLimb.RIGHT_ARM,
                PlayerLimb.LEFT_FOREARM,
                PlayerLimb.RIGHT_FOREARM
            ),
            EquipmentSlot.LEGS, Set.of(PlayerLimb.HIP, PlayerLimb.LEFT_LEG, PlayerLimb.RIGHT_LEG),
            EquipmentSlot.FEET, Set.of(PlayerLimb.LEFT_FORELEG, PlayerLimb.RIGHT_FORELEG)
        );
        var suits = List.of("aegis", "ranger", "arcanist");
        var builder = PlayerModel.builder().targetVersion("26.4");
        for (var suit : suits) {
            var path = "/assets/rpg/equipment/" + suit + ".bbmodel";
            try (var input = Objects.requireNonNull(getClass().getResourceAsStream(path))) {
                builder.equipment(ResourceKey.of("rpg", suit), input);
            }
        }
        var model = builder.build();
        for (var suit : suits) {
            var asset = ResourceKey.of("rpg", suit);
            joints.forEach((slot, expected) -> {
                var data = EquipmentData.builder().asset(asset).slot(slot).build();
                assertEquals(expected, model.equipment(data).parts().keySet(), asset + " " + slot);
            });
        }
    }
}
