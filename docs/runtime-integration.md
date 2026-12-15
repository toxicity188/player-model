# Runtime integration

Use the compiled snapshot that matches the client's loaded pack. Keep one skin, an optional cape and a separate `CompiledParts` for each equipment slot. Call `CompiledParts.compose` on these cached layers whenever one changes. Apply one item per visible joint.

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
| `strings()` | Slot i starts at 3 × i. The three positions hold asset, pattern and texture. Gaps are empty strings. Trailing unused entries may be absent. |
| `colors()` | Slot blocks precede skin pixels. Each block holds one primary dye, eight trim shades and any extra dyes needed by the widest definition for that slot on this joint. Unused positions are white. Base pixels precede overlays. |
| `floats()` | Three-level overlay alpha starts at 0. Each value is 0, 1 or 2. |
| `flags()` | Flag 0 enables skin, flag 1 selects slim arms and flag 2 + i enables slot i. Binary overlay flags follow all slot flags. |

Each limb numbers only its compiled slots, starting at zero in HEAD, CHEST, LEGS, FEET order. For vanilla shins, LEGS and FEET use flags 2 and 3, strings 0–2 and 3–5, and colors 0–8 and 9–17. The first skin pixel then uses color 18. Custom assets can change the offsets. The compiler writes independent selectors and runtime composition fills their values. Never concatenate lists manually.

Native glint affects the entire item. If either shin layer requests glint, the sample adapter enables it on the whole shin including the skin. A native helmet or skull requires its own platform stack and HEAD transform when displayed alongside the skin. Wings and capes retain independent items.

`ModelData` copies lists in order. Its key, lists and list elements must be non-null. The constructor rejects invalid RGB values and non-finite floats with `IllegalArgumentException`. The compiled results already satisfy these constraints.

## Keep overlapping attachments

Cache selections separately. In this example the caller passes a cached skin and a model built with vanilla assets.

```java
import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.pack.ResourceKey;

public final class Outfit {
    public static void show(PlayerModel model, CompiledParts skin) {
        var iron = ResourceKey.parse("minecraft:iron");
        var gold = ResourceKey.parse("minecraft:gold");
        var leggings = model.equipment(EquipmentData.of(iron, EquipmentSlot.LEGS));
        var boots = model.equipment(EquipmentData.of(gold, EquipmentSlot.FEET));
        var dressed = CompiledParts.compose(skin, leggings, boots);
        var withoutBoots = CompiledParts.compose(skin, leggings);
        var shin = PlayerLimb.LEFT_FORELEG;
        System.out.println(dressed.part(shin).flags());
        System.out.println(withoutBoots.part(shin).flags());
    }
}
```

Use zero or one skin and at most one selection per slot from the same build. Input order is immaterial. Omit a layer or pass `CompiledParts.EMPTY` to hide it. Compose the original inputs again after an edit. Duplicate slots, mixed builds and nested composites throw `IllegalArgumentException`. Skin pixels are encoded only by `skin(...)`.

The 1.0.0 public record constructor is gone. Obtain snapshots from the compiler. The immutable maps `parts()` and `wings()` follow enum order. A missing limb returns null. Clear obsolete displays when an attachment disappears, including both wings after removing elytra.

## Position the joints

Use `FIXED` for the reference pose. At yaw zero the player faces world +Z. With feet at the origin, convert [Blockbench pivots](custom-equipment.md#authoring-and-coordinates) to blocks using `(-x, y, -z) / 16`. All twelve `PlayerLimb` pivots have Z zero. Place each item at `(-limb.x() / 16, limb.y() / 16, 0)` with unit scale and no extra rest rotation.

For example, the left upper arm sits at `(5, 22, 0) / 16`. Apply the joint pose once to its composite item. For a parent-relative rig, subtract the parent's rest pivot from the child's before applying the parent transform. Apply the player's world transform once.

## Wings and capes

- **Elytra** — read `wings()` even if `parts()` is empty. In display space, place `Wing.LEFT` at `(4.6875, 22.5, -1.875) / 16` and `Wing.RIGHT` at `(-4.6875, 22.5, -1.875) / 16`. Apply uniform scale 0.9375. For the folded pose use `Rz(±15°) Rx(15°)`, positive roll on the left and negative on the right. Apply X first. Increase roll to ±65° for a spread pose.
- **Cape** — attach the separate item from `model.cape(image)` by its top edge. The reference pivot is `(0, 22.75, 2)` in Blockbench pixels or `(0, 22.75, -2) / 16` in display space. The model already includes the 0.9375 size factor. Keep the item at unit scale. To clear a chestplate, move it another −1/16 block along local display Z.

Drive these attachments from the torso pose. Your renderer controls cape visibility with elytra, motion, interpolation, item lifetime and cleanup. The compiler never creates a scene or downloads a profile.

[All guides](README.md)
