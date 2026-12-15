# PlayerModel

PlayerModel compiles skins, capes and equipment into a resource pack for Minecraft Java Edition. At runtime, combine the skin and equipped slots into **one item per joint**. Your renderer positions and animates the twelve joints.

[![Maven Central](https://img.shields.io/badge/Maven_Central-2.0.0-blue)](https://central.sonatype.com/artifact/io.github.toxicity188/playermodel/2.0.0)
[![Java](https://img.shields.io/badge/Java-21%2B-blue)](#compatibility)
[![License](https://img.shields.io/badge/license-MIT-blue)](LICENSE)

![Aegis plate, Ranger leathers and Arcanist robes in Minecraft Java Edition](docs/images/armor.png)

## Installation

Use Java 21 or newer. PlayerModel has no server or rendering engine dependency.

### Gradle Kotlin DSL

```kotlin
repositories {
    mavenCentral()
}

dependencies {
    implementation("io.github.toxicity188:playermodel:2.0.0")
}
```

### Gradle Groovy DSL

```groovy
repositories {
    mavenCentral()
}

dependencies {
    implementation 'io.github.toxicity188:playermodel:2.0.0'
}
```

### Maven

```xml
<dependency>
    <groupId>io.github.toxicity188</groupId>
    <artifactId>playermodel</artifactId>
    <version>2.0.0</version>
</dependency>
```

## Quick start

Save [Aegis](test-plugin/src/main/resources/assets/rpg/equipment/aegis.bbmodel) as `aegis.bbmodel` beside a Classic 64×64 `skin.png` in your working directory. This example needs no client JAR or network access.

```java
import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import io.github.toxicity188.playermodel.skin.SkinType;

import javax.imageio.ImageIO;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class QuickStart {
    public static void main(String[] args) throws IOException {
        var aegis = ResourceKey.parse("rpg:aegis");
        var model = PlayerModel.builder()
            .equipment(aegis, Files.readAllBytes(Path.of("aegis.bbmodel")))
            .build();
        System.out.println(model.resources().size() + " pack entries");

        var image = ImageIO.read(new File("skin.png"));
        if (image == null) throw new IOException("Cannot decode skin.png");
        var skin = model.skin(image, SkinType.CLASSIC);
        var helmet = model.equipment(EquipmentData.of(aegis, EquipmentSlot.HEAD));
        var outfit = CompiledParts.compose(skin, helmet);
        outfit.parts().forEach((joint, item) -> System.out.println(joint + " " + item.itemModel()));
    }
}
```

1. **Compile once per pack.** [Write the entries](docs/resource-pack.md#write-a-zip) from `model.resources()`, add client-specific metadata and deliver the pack.
2. **Cache the skin and each occupied slot.** When equipment changes, compose the cached inputs again. Omit the helmet to remove it.
3. **Apply each joint item** after the client loads the pack. Replace the item model and all four [Custom Model Data lists](docs/runtime-integration.md#apply-an-item). Native glint affects the entire joint item, including skin and overlapping armor.

## Features

| [Texture variants](docs/equipment.md#equipment-textures-and-trims) | [Dye](docs/equipment.md#dye-and-trim-a-leather-chestplate) | [Trim masks](docs/custom-equipment.md#paint-a-trim-mask) |
| --- | --- | --- |
| ![Dusk variants](docs/images/dusk.png) | ![Red dye on cloth and fasteners](docs/images/dye.png) | ![Diamond trim on all three sets](docs/images/trim.png) |

- [Encode Classic or Slim skins](docs/skins.md), toggle six outer layers and attach a cape.
- [Load vanilla armor and elytra](docs/vanilla-assets.md) or [author custom gear in Blockbench](docs/custom-equipment.md#reference-sets).
- [Compose overlapping slots](docs/runtime-integration.md#keep-overlapping-attachments) and pose the resulting items with your own rig.

## Compatibility

Pack tests cover Minecraft Java Edition **1.21.4, 26.3 and 26.4**. The screenshots show **26.4**. Choose the [pack format and rotation mode](docs/compatibility.md) for your client. When upgrading to 2.0.0, regenerate the pack and replace cached item data together.

[Getting started](docs/getting-started.md) · [All guides](docs/README.md)

## License

[MIT License](LICENSE). Keep the [copyright and attribution notices](NOTICE) with redistributed copies.
