# Compiler configuration

Use `PlayerModel.builder()` to choose how a client will interpret the generated files. The defaults build skin and cape resources offline. Equipment requires a source.

## Compile for two display contexts

This example loads the [example pack root](../examples) and prepares rotated equipment for a fixed display and a third-person left hand.

```java
import com.google.gson.Gson;
import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.model.DisplayContext;
import io.github.toxicity188.playermodel.model.RotationMode;

import java.nio.file.Path;

public final class Wardrobe {
    public static PlayerModel compile(Path root, Gson gson) {
        return PlayerModel.builder()
            .namespace("wardrobe")
            .gson(gson)
            .rotationMode(RotationMode.LEGACY)
            .displayContexts(DisplayContext.FIXED, DisplayContext.THIRD_PERSON_LEFT_HAND)
            .equipmentDirectory(root)
            .build();
    }
}
```

## Choose the settings

| Option | Default | Effect |
| --- | --- | --- |
| `namespace` | `playermodel` | Sets the generated pack namespace. Input keys such as `example:knight` retain their identity. |
| `gson` | Built-in configuration | Derives a configuration for input binding and pack JSON. The supplied Gson stays unchanged. Field names, strict parsing and numeric validation follow the file formats. Use compatible, thread-safe adapters. |
| `omitMinecraftNamespace` | `true` | Shortens `minecraft:` identifiers in JSON and matching item strings. Set to `false` for explicit prefixes. Pack paths and canonical keys stay qualified. |
| `targetVersion` | Source version | Checks that an optional vanilla source has the exact specified ID. It selects neither rotation mode nor pack metadata. |
| `rotationMode` | `LEGACY` | Chooses the [cube rotation format](compatibility.md). |
| `displayContexts` | `FIXED` | Replaces all contexts for legacy group rotations. Duplicates collapse in enum order. Identity groups and `FREE` omit the display transform. |
| `binaryOverlays` | `false` | Switches [skin transparency](skins.md) from three float levels to flags. |
| `obfuscate` and `naming` | Off and unset | Control [output paths](resource-pack.md#allocate-paths). Explicit mappers take precedence. |

Use lowercase ASCII letters, digits, `_`, `-` and `.` in a namespace or path segment. Use `/` between path segments. Empty segments, `.` and `..` are invalid. `ResourceKey.parse("iron")` means `minecraft:iron` even when the output namespace is `wardrobe`.

## Reuse a builder

The mutable builder is single-threaded and reusable. Calling `build()` creates a new immutable, thread-safe `PlayerModel`. Later changes to the builder leave earlier results intact.

- Each `equipmentDirectory` or `equipment` call adds a source. Each `vanillaAssets` call replaces the previous vanilla source.
- Directories and local JARs are read on each build. Model bytes, PNG bytes and palette lists are copied on registration. Stream inputs are read immediately and remain yours to close.
- Registrations and custom naming functions persist across builds. Start with a new builder to discard previous registrations.

## Invalid configurations

Pass non-null inputs unless a parameter explicitly allows absence. Invalid keys, an empty context list or `DisplayContext.NONE` cause `IllegalArgumentException`. An oversized model byte array also throws `IllegalArgumentException`. Reading an oversized or unreadable model stream throws `UncheckedIOException`.

Build-time failures include conflicting registrations, malformed assets and mismatched vanilla versions. Keep the previous snapshot if a new build fails.

[All guides](README.md)
