# Equipment

Select one asset per slot. A selection combines a logical asset key with optional dye, texture variant and trim. The same compiled pack can serve players wearing different combinations.

## Dye and trim a leather chestplate

Use a model built with [vanilla assets](vanilla-assets.md) containing leather, the sentry pattern and the gold palette.

```java
import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.pack.ResourceKey;

public final class Armor {
    public static CompiledParts chest(PlayerModel model) {
        var leather = ResourceKey.parse("minecraft:leather");
        var selection = EquipmentData.builder(leather, EquipmentSlot.CHEST)
            .color(0xAA3311)
            .trim(ResourceKey.parse("minecraft:sentry"), ResourceKey.parse("minecraft:gold"))
            .build();
        return model.equipment(selection);
    }
}
```

Use `EquipmentData.of(asset, slot)` for the original textures, default dyes and no trim. The single-threaded selection builder supports `clearColor()`, `clearTexture()` and `clearTrim()`. Each `build()` captures an immutable selection. A missing asset or slot causes `NullPointerException` at build time. An out-of-range dye causes `IllegalArgumentException`.

In the resulting selection, `color()` and `texture()` are nullable. A missing trim has both `pattern()` and `material()` set to `null`. Supplying only one to the record constructor throws `IllegalArgumentException`.

## Find available choices

Populate selectors from the compiled snapshot. The following registries are immutable and have no guaranteed key order.

| Query | Meaning |
| --- | --- |
| `equipmentSlots()` | Asset keys mapped to available slots, including wing equipment |
| `textures(asset, slot)` | Registered variants, excluding the original texture |
| `trims(asset, slot)` | Pattern keys with masks for this combination |
| `trimPalettes()` | Shared material keys mapped to eight RGB colors in shade order |

Check `equipmentSlots()` first. An empty variant or pattern set can mean either an unknown pair or a valid pair with no options.

## Equipment textures and trims

Download the [three Aegis files](custom-equipment.md#reference-sets) into one directory. Pass that directory to `compile`. The example registers the Dusk texture and Filigree mask on every slot and supplies an eight-color copper palette.

```java
import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.pack.ResourceKey;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class Aegis {
    private static final ResourceKey ASSET = ResourceKey.parse("rpg:aegis");
    private static final ResourceKey DUSK = ResourceKey.parse("rpg:dusk");
    private static final ResourceKey FILIGREE = ResourceKey.parse("rpg:filigree");
    private static final ResourceKey COPPER = ResourceKey.parse("rpg:copper");

    public static PlayerModel compile(Path directory) throws IOException {
        var dusk = Files.readAllBytes(directory.resolve("aegis_dusk.png"));
        var mask = Files.readAllBytes(directory.resolve("aegis_trim.png"));
        var builder = PlayerModel.builder()
            .equipment(ASSET, Files.readAllBytes(directory.resolve("aegis.bbmodel")))
            .trimPalette(COPPER, List.of(
                0xFFEADD, 0xFFD0AD, 0xECA378, 0xD17E52,
                0xA75D3D, 0x7D432D, 0x532C21, 0x321815
            ));
        for (var slot : EquipmentSlot.values()) {
            builder.texture(ASSET, slot, DUSK, 0, dusk);
            builder.trimTexture(ASSET, slot, FILIGREE, 0, mask);
        }
        return builder.build();
    }

    public static CompiledParts equip(PlayerModel model, EquipmentSlot slot) {
        var selection = EquipmentData.builder(ASSET, slot)
            .texture(DUSK)
            .trim(FILIGREE, COPPER)
            .build();
        return model.equipment(selection);
    }
}
```

A binding is the zero-based Blockbench texture index or `0` for a vanilla preset. A variant replaces the base texture for that binding. Other bindings and upper layers remain intact. Repeat the registration for other bindings that need changes. Match the UV aspect ratio and artwork layout. A higher resolution is allowed within the image limits.

Dye accepts `0x000000` through `0xFFFFFF` and replaces every dyeable layer's default. Untinted layers keep their original appearance. A trim combines a mask with eight palette colors. If the palette key matches the selected variant or, without a variant, the asset key, a registered `_darker` palette takes precedence when available.

Compare each choice on its own. The last view uses the vanilla diamond palette. The example above combines Dusk with a custom copper trim.

| Dusk | Dye (`0xFF3761`) | Filigree with diamond |
| --- | --- | --- |
| ![Dusk](images/dusk.png) | ![Dyed accents](images/dye.png) | ![Diamond trim](images/trim.png) |

## Resolve and clear slots

| Situation | Result |
| --- | --- |
| Registered pair | `equipment(data)` and `findEquipment(data)` return the parts of that slot. |
| Unknown asset or slot | `equipment` throws `IllegalArgumentException`. `findEquipment` returns `null`. |
| Invalid variant, pattern or palette on a known pair | Both methods throw `IllegalArgumentException`. |
| Valid selection with no geometry at a joint | `part(limb)` returns `null`. |
| Player removes equipment | Omit the slot or pass `CompiledParts.EMPTY` when recomposing. |

Vanilla `HEAD` covers the head. `CHEST` armor covers chest, waist and upper arms. `LEGS` covers the hip and both segments of each leg. `FEET` covers both lower legs. The vanilla armor preset has no forearm parts. `minecraft:elytra` uses `CHEST` and returns [wings](runtime-integration.md#wings-and-capes).

Keep one cached selection per slot. Pass the skin and all occupied slots to [CompiledParts.compose](runtime-integration.md#keep-overlapping-attachments). The result contains a single `LEFT_FORELEG` item even when both leggings and boots cover it.

[All guides](README.md)
