# Custom equipment in Blockbench

Author static equipment as a Generic Model in Blockbench. Start from a copy of the [joint template](../examples/template.bbmodel) or inspect the [finished knight](../examples/assets/example/equipment/knight.bbmodel). Keep the reference body excluded from export.

## Reference sets

Open a model in Blockbench and expand the four slot groups. Each file embeds a 128×128 base atlas at index 0 and fixed details at index 1. The two companion PNGs share the base UV layout.

| Model | Study | Dusk texture | Trim mask |
| --- | --- | --- | --- |
| [Aegis](../test-plugin/src/main/resources/assets/rpg/equipment/aegis.bbmodel) | A dyed plume and tabard over steel plates | [Dusk](../test-plugin/src/main/resources/assets/rpg/equipment/aegis_dusk.png) | [Filigree](../test-plugin/src/main/resources/assets/rpg/equipment/aegis_trim.png) |
| [Ranger](../test-plugin/src/main/resources/assets/rpg/equipment/ranger.bbmodel) | An open hood, asymmetric shoulders and a pack | [Dusk](../test-plugin/src/main/resources/assets/rpg/equipment/ranger_dusk.png) | [Filigree](../test-plugin/src/main/resources/assets/rpg/equipment/ranger_trim.png) |
| [Arcanist](../test-plugin/src/main/resources/assets/rpg/equipment/arcanist.bbmodel) | A tilted hat tip and robe panels split across the legs | [Dusk](../test-plugin/src/main/resources/assets/rpg/equipment/arcanist_dusk.png) | [Filigree](../test-plugin/src/main/resources/assets/rpg/equipment/arcanist_trim.png) |

![Back view of the robe, pack and helmet plume](images/back.png)

Edit the base atlas first. Keep roughly one pixel per model unit. If you move a face in the UV editor, move the same pixels in the Dusk texture and mask. Keep the texture order when saving. [Register the companion files](equipment.md#equipment-textures-and-trims) before selecting them.

## Load the knight

Pass the directory **containing** `assets` to the compiler. With `examples` as the root, `assets/example/equipment/knight.bbmodel` becomes `example:knight`. Nested paths work too. For example, `assets/guild/equipment/heavy/guard.bbmodel` becomes `guild:heavy/guard`.

```java
import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.pack.ResourceKey;

import java.nio.file.Path;

public final class CustomArmor {
    public static PlayerModel compile(Path root) {
        return PlayerModel.builder().equipmentDirectory(root).build();
    }

    public static CompiledParts wear(PlayerModel model) {
        var selection = EquipmentData.builder(ResourceKey.parse("example:knight"), EquipmentSlot.CHEST)
            .color(0x3867BA)
            .build();
        return model.equipment(selection);
    }
}
```

For a self-contained model with embedded PNGs, register `equipment(asset, bytes)` or `equipment(asset, stream)` on the builder instead. Use UTF-8 JSON. The caller closes the stream.

## Authoring and coordinates

1. Keep only the slot roots you need. Use the exact names `helmet` (`HEAD`), `chestplate` (`CHEST`), `leggings` (`LEGS`) and `boots` (`FEET`).
2. Add groups for the joints that carry your cubes. In the example below, `plate`, `shoulder` and `cuff` are cubes. The cuff follows the forearm and accepts dye.
3. Place the model in the template's standing pose. Split geometry at every joint that needs to bend. Give each exported face a texture and explicit UVs.

```text
chestplate
  pc_chest
    plate
  pla_upper
    shoulder
    plfa_dyed_lower
      cuff
```

Use the player's anatomical left and right. Coordinates below are Blockbench pixels from the feet, with Y up and Z zero at every pivot. Classic and Slim share these pivots.

| Joint | Group tag | X | Y |
| --- | --- | ---: | ---: |
| `HEAD` | `ph` | 0 | 22.5 |
| `CHEST` | `pc` | 0 | 18.75 |
| `WAIST` | `pw` | 0 | 15 |
| `HIP` | `phip` | 0 | 11.25 |
| `LEFT_ARM` | `pla` | −5 | 22 |
| `RIGHT_ARM` | `pra` | 5 | 22 |
| `LEFT_FOREARM` | `plfa` | −5 | 16.5 |
| `RIGHT_FOREARM` | `prfa` | 5 | 16.5 |
| `LEFT_LEG` | `pll` | −1.875 | 11.25 |
| `RIGHT_LEG` | `prl` | 1.875 | 11.25 |
| `LEFT_FORELEG` | `plfl` | −1.875 | 5.625 |
| `RIGHT_FORELEG` | `prfl` | 1.875 | 5.625 |

The compiler applies parent transforms around the authored origins before subtracting the joint pivot. Leave cubes in the reference pose. Subtracting the pivot yourself moves them twice. See [display coordinates](runtime-integration.md#position-the-joints).

### Group names

- Tags apply to groups. Prefix matching is case-insensitive. Separate tokens with underscores and reserve the last token for the name. Parsing stops at the first ordinary word. `pc_plate` binds to the chest. `plate_pc` does not.
- Untagged descendants inherit their parent's joint. A nested tag switches the attachment for that subtree and keeps the parent transforms. An exact limb name such as `left_arm` can bind an otherwise unbound group.
- Use `dyed_pc_cloth`, `pc_dyed_cloth` or a group named `dyed` inside a bound group. Dye propagates through nested joint changes and defaults to white. Other cubes retain their textures.
- Conflicting tags such as `ph_pc_mask`, unbound exported cubes and empty visible slot roots fail compilation.

### Textures and faces

Use Blockbench 4.x inline groups or 5.x group references. Keep UUIDs unique and references intact. Use static cubes, explicit face UVs, quarter-turn face rotations and the correct texture resolution. Group and cube rotations use degrees. Visibility and export default to enabled. Turning either off excludes that subtree.

Embed PNGs or set `relative_path` to a PNG beside or below the model. Use forward slashes. Directory sources can resolve these relative files. Byte and stream sources have no base directory. Avoid URLs, absolute paths, `..` and links outside the authorized root.

### Paint a trim mask

Make a PNG with the same UV layout and aspect ratio as the target texture. Leave uncovered pixels transparent. Each grayscale band selects one color from the palette, from 224–255 for the first color through 192–223 for the second down to 0–31 for the eighth. Alpha controls coverage. A face can carry trim without being dyeable.

Name the mask texture `trim.0.border.png` to target texture index `0` and pattern `example:border` in `example:knight`. Leave the mask unassigned to faces. It applies to slots using that binding. Count every texture array entry, including masks, when assigning indices. Register a palette or reuse a vanilla palette. Alternatively, [register a mask in Java](equipment.md#equipment-textures-and-trims) for a specific slot.

## Check the result

Look up the asset in `equipmentSlots()` and the pattern in `trims(asset, slot)`. Cubes merge by slot and limb. A missing limb means that slot contributes no model there. The same ID can supply several slots, but each asset and slot pair must be unique. Duplicate mask or variant assignments for the same binding also fail.

Animation tracks are ignored. Meshes and IK elements are unsupported. Check [input limits and rotation bounds](compatibility.md) if an export fails.

[All guides](README.md)
