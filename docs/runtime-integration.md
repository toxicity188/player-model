# Runtime integration

Use the compiled snapshot that matches the client's loaded pack. Keep one skin, an optional cape and a separate `CompiledParts` for each equipment slot. Each occupied attachment needs its own item state.

## Apply an item

This adapter uses a mutable Java map to illustrate an item's component storage. Replace the two `put` calls with your platform's component setters and convert values to its native types. Run the update on the thread that owns the item.

```java
import io.github.toxicity188.playermodel.model.ModelData;

import java.util.Map;

public final class ItemComponents {
    public static void apply(Map<String, Object> item, ModelData data) {
        item.put("minecraft:item_model", data.itemModel().toString());
        item.put("minecraft:custom_model_data", Map.of(
            "strings", data.strings(),
            "colors", data.colors(),
            "floats", data.floats(),
            "flags", data.flags()
        ));
    }
}
```

**On every update, replace the item model and all four Custom Model Data (CMD) lists, including empty lists.** Appending values or skipping empty lists can leave an old texture, dye or visibility condition active. Keep colors as 24-bit RGB integers. Pass strings through unchanged, including empty strings and shortened Minecraft keys.

| Value | What the client reads |
| --- | --- |
| `itemModel()` | A `ResourceKey` for the item definition. Use the key without a file extension or `assets/` prefix. |
| `strings()` | Equipment asset at 0, optional pattern at 1 and optional variant at 2. A variant without a trim uses an empty string at 1. |
| `colors()` | Skin base pixels then overlays, or 372 cape pixels. Equipment uses dye at 0, trim shades at 1–8 and extra layer dyes from 9. Unused dye and trim positions default to white. |
| `floats()` | Finite values. Default skin overlays use 0, 1 and 2 starting at index 0. |
| `flags()` | Boolean visibility starting at index 0 for binary skin overlays. |

The generated item definition already knows these indices. Do not concatenate data from different items or add index offsets. Apply effects such as glint only to the intended equipment items.

`ModelData` copies lists in order. Its key, lists and list elements must be non-null. The constructor rejects invalid RGB values and non-finite floats with `IllegalArgumentException`. The compiled results already satisfy these constraints.

## Keep overlapping attachments

Use the slot and limb together as the equipment identity. For example, vanilla leggings and boots both supply a lower leg. The skin beneath them is a third item. This example keeps the two equipment layers available independently.

```java
import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.model.ModelData;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.pack.ResourceKey;

import java.util.EnumMap;
import java.util.Map;

public final class Outfit {
    public static Map<EquipmentSlot, ModelData> lowerLeg(PlayerModel model) {
        var iron = ResourceKey.parse("minecraft:iron");
        var layers = new EnumMap<EquipmentSlot, ModelData>(EquipmentSlot.class);
        for (var slot : new EquipmentSlot[] {EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            var parts = model.equipment(EquipmentData.of(iron, slot));
            var part = parts.part(PlayerLimb.LEFT_FORELEG);
            if (part != null) layers.put(slot, part);
        }
        return layers;
    }

    public static CompiledParts elytra(PlayerModel model) {
        return model.equipment(EquipmentData.of(ResourceKey.parse("elytra"), EquipmentSlot.CHEST));
    }
}
```

`parts()` and `wings()` are immutable maps in their respective enum orders. Missing geometry has no entry. `part(limb)` returns `null` for that limb. On each slot update, remove old keys absent from the new maps, then create or update the remaining items. Use `CompiledParts.EMPTY` to clear a slot. Switching from elytra to armor must remove both wings.

## Position the joints

Use `FIXED` for the reference pose. At yaw zero the player faces world +Z. With feet at the origin, convert [Blockbench pivots](custom-equipment.md#authoring-and-coordinates) to blocks using `(-x, y, -z) / 16`. All twelve `PlayerLimb` pivots have Z zero. Place each item at `(-limb.x() / 16, limb.y() / 16, 0)` with unit scale and no extra rest rotation.

For example, the left upper arm sits at `(5, 22, 0) / 16`. Apply the same joint pose to all skin and equipment items at that pivot. For a parent-relative rig, subtract the parent's rest pivot from the child's before applying the parent transform. Apply the player's world transform once.

## Wings and capes

- **Elytra** — read `wings()` even if `parts()` is empty. In display space, place `Wing.LEFT` at `(4.6875, 22.5, -1.875) / 16` and `Wing.RIGHT` at `(-4.6875, 22.5, -1.875) / 16`. Apply uniform scale 0.9375. For the folded pose use `Rz(±15°) Rx(15°)`, positive roll on the left and negative on the right. Apply X first. Increase roll to ±65° for a spread pose.
- **Cape** — attach the separate item from `model.cape(image)` by its top edge. The reference pivot is `(0, 22.75, 2)` in Blockbench pixels or `(0, 22.75, -2) / 16` in display space. The model already includes the 0.9375 size factor. Keep the item at unit scale. To clear a chestplate, move it another −1/16 block along local display Z.

Drive these attachments from the torso pose. Your renderer controls cape visibility with elytra, motion, interpolation, item lifetime and cleanup. The compiler never creates a scene or downloads a profile.

[All guides](README.md)
