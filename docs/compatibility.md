# Compatibility

PlayerModel requires **Java 21 or newer**. The library uses Java desktop image classes, Gson and JOML. Custom runtime images need the relevant JDK modules, including `java.desktop` for images and `java.net.http` for downloads.

Choose the resource-pack format and rotation mode for the **client that loads the pack**. A source JAR version alone cannot establish rendering compatibility.

## Choose a rotation mode

For a 26.4 client and a custom equipment root, use the following configuration to emit multi-axis rotations.

```java
import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.model.RotationMode;

import java.nio.file.Path;

public final class FreeRotations {
    public static PlayerModel compile(Path root) {
        return PlayerModel.builder()
            .equipmentDirectory(root)
            .rotationMode(RotationMode.FREE)
            .build();
    }
}
```

| Java Edition client | Resource-pack format | Rotation choice | Verification |
| --- | --- | --- | --- |
| 1.21.4 | 46 | `LEGACY` | Official client JAR and generated pack tests |
| 26.3 | 97.1 | `LEGACY` or `FREE` | Official client JAR and generated pack tests |
| 26.4 | 104.0 | `LEGACY` or `FREE` | Official client JAR, generated pack tests and in-game rendering |

The earliest tested item definition format is 1.21.4. The table covers specific versions. It gives no guarantee for intervening or future clients. A successful download or extraction checks only part of the workflow.

## Pack metadata

For 1.21.4, use `"pack_format": 46` as in the [ZIP writer](resource-pack.md#write-a-zip). For a pack targeting only 26.4, put this in `pack.mcmeta` at the archive root.

```json
{
  "pack": {
    "description": "Player models",
    "min_format": [104, 0],
    "max_format": [104, 0]
  }
}
```

For 26.3, use `[97, 1]` for both bounds. The application owns this file. `targetVersion` checks the configured vanilla source ID only.

## Rotation and display limits

- `LEGACY` is the default. It combines a shared display rotation with a single-axis element rotation of 0°, ±22.5° or ±45°. Include every display context in which the client will show rotated equipment.
- `FREE` writes element X, Y and Z angles directly. The client applies X, then Y, then Z. This requires the multi-axis format introduced in 1.21.11. Directional shading can differ from `LEGACY`.
- `displayContexts` accepts `FIXED`, `HEAD`, `GUI`, `GROUND`, `ON_SHELF` and the first- and third-person left and right hand contexts. Use only keys recognized by your client. For example, 1.21.4 has no `ON_SHELF`. Left-hand contexts account for mirrored Y and Z angles. The renderer still chooses the active context.
- Identity groups and `FREE` omit the group display transform. Switching mode or contexts can change generated files. Rebuild the matching pack.

## Input limits

Keep local item element bounds within −16 to 32 after conversion, including inflation. If a placement cannot be represented, adjust the geometry or split the cube. The compiler rejects unsupported placements.

Limit individual model JSON and PNG files to 8 MiB, JSON nesting to 128 and Blockbench textures to 128 per model. PNG dimensions are limited to 2048×2048 and trim masks to 512×512. [Skin and cape dimensions](skins.md) are fixed separately. Use trusted source roots and keep a known-good snapshot available when reloading.

[All guides](README.md)
