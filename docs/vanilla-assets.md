# Vanilla assets

Load armor, wings and trim resources from a local Java Edition client JAR, a verified download or your own in-memory files. Skin and cape encoding work without any of these inputs.

## Load an exact version

```java
import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.vanilla.VanillaAssets;

import java.nio.file.Path;
import java.util.HashMap;

public final class ClientAssets {
    public static PlayerModel offline(Path jar) {
        var source = VanillaAssets.fromJar("26.4", jar);
        return PlayerModel.builder().targetVersion("26.4").vanillaAssets(source).build();
    }

    public static VanillaAssets download(Path cache) {
        return VanillaAssets.download("26.4", cache);
    }

    public static VanillaAssets replaceIron(VanillaAssets source, byte[] png) {
        var files = new HashMap<String, byte[]>();
        source.extract().forEach((path, entry) -> files.put(path, entry.bytes()));
        files.put("assets/minecraft/textures/entity/equipment/humanoid/iron.png", png);
        return VanillaAssets.of(source.version(), files);
    }
}
```

Pass the returned `VanillaAssets` to `builder.vanillaAssets(source)` before building. Use `replaceIron` for an edited pack with a new base image. To switch between several registered images at runtime, use [texture variants](equipment.md#equipment-textures-and-trims).

## Choose a source

- `fromJar` records a local path. The caller owns the file. Compilation or extraction opens it and checks the embedded version ID if present.
- `download` contacts Mojang for the exact version and client metadata, even with a cached JAR. It verifies size and SHA-1, reuses a valid `<version>.jar` and replaces a bad cache entry atomically. Use `fromJar` for offline operation.
- `download(version, cache, gson, http)` accepts your Gson and a caller-owned `HttpClient` with redirects disabled. The library leaves that client open. Configure downloads separately from compiler Gson settings.
- `of` copies the map contents immediately. Use original pack paths, up to 8 MiB per file and 128 MiB total. To combine edits with JAR contents, merge them into one map before calling `of`.

## Supply an equipment definition

For `example:linen`, supply the following UTF-8 JSON as `assets/example/equipment/linen.json`. Each texture reference resolves in the directory for its layer type. The undyed color here is white.

```json
{
  "layers": {
    "humanoid": [
      { "texture": "example:linen", "dyeable": { "color_when_undyed": 16777215 } },
      { "texture": "example:stitching" }
    ],
    "humanoid_leggings": [
      { "texture": "example:linen" }
    ]
  }
}
```

Supply these files in the same map. The second body layer stays untinted.

```text
assets/example/textures/entity/equipment/humanoid/linen.png
assets/example/textures/entity/equipment/humanoid/stitching.png
assets/example/textures/entity/equipment/humanoid_leggings/linen.png
```

Layer order matters. `humanoid` supplies head, chest and feet. `humanoid_leggings` supplies legs. For a wing asset use `wings` and `textures/entity/equipment/wings/`. Omit unused layer types. A present layer list must contain entries with resolvable texture references.

For vanilla-style trims, use these paths relative to `assets/<namespace>/`.

| Input | Path |
| --- | --- |
| Body or leggings mask | `textures/trims/entity/humanoid/<pattern>.png` or `textures/trims/entity/humanoid_leggings/<pattern>.png` |
| Material palette, 8×1 pixels | `textures/palettes/trim/<material>.png` or `textures/trims/color_palettes/<material>.png` |
| Base shades in the `minecraft` namespace | `textures/palettes/trim_base.png`, then `textures/trims/color_palettes/trim_palette.png` as fallback |

Match every visible mask pixel to a base shade. Without a base palette, use [eight grayscale bands](custom-equipment.md#paint-a-trim-mask). Duplicate material IDs across layouts fail.

## Inspect the result and handle errors

`extract()` returns a validated, immutable map of original paths to `PackResource` entries, sorted by path. It writes nothing and downloads nothing. Skip extraction if you only need `build()`. Use `model.resources()` for the generated client pack.

Invalid assets, version mismatches and malformed metadata can throw `IllegalArgumentException`. Transport, integrity, interruption and cache failures during download throw `UncheckedIOException`. Decide whether to keep the previous snapshot or explicitly build without vanilla equipment. Keep client JARs and extracted game assets out of your distribution.

[All guides](README.md)
