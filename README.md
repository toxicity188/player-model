# PlayerModel

PlayerModel is a Java library that compiles player skins, capes and equipment for Minecraft Java Edition. It generates resource-pack entries and gives you the item model and Custom Model Data for each attachment. You choose how to render and animate them.

[![Maven Central](https://img.shields.io/badge/Maven_Central-pre--release-lightgrey)](#installation)
[![License](https://img.shields.io/badge/license-MIT-blue)](LICENSE)
[![Java](https://img.shields.io/badge/Java-21%2B-blue)](#compatibility)
[![Build passed locally](https://img.shields.io/badge/build-passed_locally-brightgreen)](.github/workflows/build.yml)

![Three custom equipment sets rendered in Minecraft, with plate armor, a hood and a jeweled robe](verification/evidence/rpg/rpg-front.png)

## Features

- Encode Classic and Slim skins, including legacy 64×32 images. Toggle outer layers independently and choose three-level or binary transparency.
- Attach a cape separately from the skin and pose the two elytra wings independently.
- Select vanilla armor by slot, apply dyes and trims, and switch registered textures and palettes at runtime.
- Author static equipment in Blockbench and bind cubes to any of twelve player joints.
- Generate resource-pack files with optional path obfuscation and choose `LEGACY` or `FREE` cube rotations.
- Use platform-independent item model keys and Custom Model Data with your own renderer.

## Compatibility

Use **Java 21 or newer**. The library has no server or rendering engine dependency. Pack tests cover Minecraft Java Edition **1.21.4, 26.3 and 26.4**. In-game rendering was checked on **26.4**. See [client formats and rotation limits](docs/compatibility.md).

## Installation

The examples use the **unreleased** version `1.0.0` configured in this checkout. [Build a local dependency](docs/getting-started.md#use-this-checkout) to try it now. Once published, use the version available on Maven Central.

### Gradle Kotlin DSL

```kotlin
repositories {
    mavenCentral()
}

dependencies {
    implementation("io.github.toxicity188:playermodel:1.0.0")
}
```

### Gradle Groovy DSL

```groovy
repositories {
    mavenCentral()
}

dependencies {
    implementation 'io.github.toxicity188:playermodel:1.0.0'
}
```

### Maven

```xml
<dependency>
    <groupId>io.github.toxicity188</groupId>
    <artifactId>playermodel</artifactId>
    <version>1.0.0</version>
</dependency>
```

## Quick start

Save as `QuickStart.java` and run with a 64×64 Classic skin named `skin.png` in the working directory. This example runs offline.

```java
import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.skin.SkinType;

import javax.imageio.ImageIO;
import java.io.File;
import java.io.IOException;

public final class QuickStart {
    public static void main(String[] args) throws IOException {
        var model = PlayerModel.builder().build();
        System.out.println(model.resources().size() + " pack entries");

        var image = ImageIO.read(new File("skin.png"));
        if (image == null) throw new IOException("Cannot decode skin.png");
        var skin = model.skin(image, SkinType.CLASSIC);
        var head = skin.part(PlayerLimb.HEAD);
        System.out.println(head.itemModel() + " uses " + head.colors().size() + " colors");
    }
}
```

Build once. [Write the pack](docs/resource-pack.md) from `model.resources()` and deliver it to the client. When the skin changes, call `skin` again. Apply the item model and all four Custom Model Data lists to each of the twelve parts.

## API guides

Start with the [developer guide](docs/README.md) or follow the [complete setup](docs/getting-started.md).

<a id="authoring-and-coordinates"></a>

[Author custom equipment and find joint pivots](docs/custom-equipment.md#authoring-and-coordinates) · [Select armor and trims](docs/equipment.md) · [Attach models at runtime](docs/runtime-integration.md)

## License

[MIT License](LICENSE). Keep the [copyright and attribution notices](NOTICE) with redistributed copies.
