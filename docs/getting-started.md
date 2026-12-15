# Getting started

Start with an offline skin pack. Add vanilla assets or custom equipment when you need them. The application that consumes PlayerModel needs Java 21 or newer.

## Install PlayerModel

Add [PlayerModel 2.0.0 from Maven Central](../README.md#installation) to your project. Use the same version when building the resource pack and creating items at runtime.

## Compile once and encode a player

Copy [PackWriter](resource-pack.md#write-a-zip) into the same source directory. Place a Classic `skin.png` in your working directory. Run `FirstPack` to create a new `players.zip` for **1.21.4** and print the model key for each joint.

```java
import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.skin.SkinType;

import javax.imageio.ImageIO;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

public final class FirstPack {
    public static void main(String[] args) throws IOException {
        var model = PlayerModel.builder().namespace("wardrobe").build();
        PackWriter.write(model, Path.of("players.zip"));

        var image = ImageIO.read(new File("skin.png"));
        if (image == null) throw new IOException("Cannot decode skin.png");
        var skin = model.skin(image, SkinType.CLASSIC);
        skin.parts().forEach((limb, data) -> System.out.println(limb + " " + data.itemModel()));
    }
}
```

## Add other inputs

Before `build()`, register [a client JAR](vanilla-assets.md) for vanilla equipment or [a pack root](custom-equipment.md) for custom models. Both inputs can share a builder. Select [rotation and display settings](configuration.md) for the consuming client.

After compilation, deliver the ZIP and wait for the client to load it. For each returned limb, [apply its item data](runtime-integration.md) at the joint pivot. The printed keys alone carry no player colors.

## When to rebuild

| Change | Action |
| --- | --- |
| Skin pixels, arm layout, visible layers or cape pixels | Encode again with the same snapshot. Skin and cape images require no registration. |
| Equipped slot, asset, dye, texture variant, trim pattern or palette | Select again using options already compiled for that combination. |
| Geometry, source PNG, registered palette or available variants | Build a new snapshot and supply the matching pack. |
| Output namespace, naming, alpha encoding, rotation mode or display contexts | Regenerate the pack and refresh affected items from the new snapshot. |

Keep the old snapshot active until the replacement pack is ready. Your application owns profile downloads, cache policy, pack delivery, item updates, rendering and animation. No per-frame compilation is required.

[All guides](README.md)
