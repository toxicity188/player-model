# Skins and capes

Give PlayerModel a decoded `BufferedImage` and the arm layout from the player profile. Supply a cape independently, even when the skin stays the same.

## Show a hat and jacket

```java
import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.model.ModelData;
import io.github.toxicity188.playermodel.skin.SkinLayer;
import io.github.toxicity188.playermodel.skin.SkinType;

import java.awt.image.BufferedImage;
import java.util.Set;

public final class Appearance {
    public static CompiledParts skin(PlayerModel model, BufferedImage image) {
        var layers = Set.of(SkinLayer.HAT, SkinLayer.JACKET);
        return model.skin(image, SkinType.SLIM, layers);
    }

    public static ModelData cape(PlayerModel model, BufferedImage image) {
        return model.cape(image);
    }
}
```

## Choose an image and layout

- **Modern skin** — use 64×64 pixels. `SkinType.CLASSIC` uses four-pixel arms and `SkinType.SLIM` uses three. Supply the type explicitly.
- **Legacy skin** — use 64×32 pixels. The encoder mirrors the opposite arm and leg into the missing regions. Choose `CLASSIC` for traditional four-pixel artwork. Legacy describes the image layout, independent of the rotation setting.
- **Cape** — use 64×32 or 64×64 pixels. Both use the same cape region in the first 17 rows. The 10×16×1 surface uses RGB even where alpha is zero.

For all outer layers, use `skin(image, type)`. For none, pass `Set.of()` as the third argument. The six controls are `HAT`, `JACKET`, `LEFT_SLEEVE`, `RIGHT_SLEEVE`, `LEFT_PANTS` and `RIGHT_PANTS`. A sleeve or trouser leg covers both segments of its limb. The jacket covers the chest, waist and hip.

![Aegis, Ranger and Arcanist on the Slim rig](images/slim.png)

The two layouts use the same [joint pivots](custom-equipment.md#authoring-and-coordinates). Custom cubes keep their authored width. Check the arm openings on both layouts.

## Read the results

`skin` returns twelve limb entries in `CompiledParts.parts()` and no wings. Each limb reserves the equipment color blocks required by the pack, followed by base RGB pixels and overlay RGB pixels. The skin and equipment visibility flags precede any binary overlay flags. Hiding a layer preserves the pixel indices. See the [CMD layout](runtime-integration.md#apply-an-item).

| Compiler setting | Overlay data | Alpha mapping |
| --- | --- | --- |
| Default | `floats()` | `round(alpha / 255 × 2)` gives 0, 1 or 2 for hidden, half opacity or opaque. |
| `binaryOverlays(true)` | `flags()` | Binary pixel visibility follows the skin, slim and slot flags. Any positive alpha is visible. |

`cape` returns one independent `ModelData` with 372 colors in north, south, east, west, up, down order. Its other lists are empty. Skin layer settings have no effect on it. [Attach the cape by its top edge](runtime-integration.md#wings-and-capes) and remove that attachment when the player has no cape.

## Input ownership

Both methods read synchronously and retain no image reference. Avoid editing the image during the call. Unsupported dimensions throw `IllegalArgumentException`. Check the result of `ImageIO.read` before encoding because an unrecognized format can return `null`.

Cache results by the inputs that affect them and the compiled snapshot. Downloading profiles and deciding when to refresh them are application concerns.

[All guides](README.md)
