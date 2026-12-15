# Resource packs

A compiled snapshot provides the entries for a resource pack. Your application supplies `pack.mcmeta`, chooses the archive format and delivers the finished pack to the client.

## Write a ZIP

This writer targets **Minecraft 1.21.4**. Use the default `LEGACY` rotation mode and a new destination path. For other clients, change the [pack metadata](compatibility.md#pack-metadata) before writing.

```java
import io.github.toxicity188.playermodel.PlayerModel;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class PackWriter {
    public static void write(PlayerModel model, Path destination) throws IOException {
        var metadata = """
            {"pack":{"description":"Player models","pack_format":46}}
            """;
        try (var zip = new ZipOutputStream(Files.newOutputStream(destination, StandardOpenOption.CREATE_NEW))) {
            zip.putNextEntry(new ZipEntry("pack.mcmeta"));
            zip.write(metadata.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();

            for (var resource : model.resources()) {
                zip.putNextEntry(new ZipEntry(resource.path()));
                resource.writeTo(zip);
                zip.closeEntry();
            }
        }
    }
}
```

## Allocate paths

The default namespace is `playermodel`. A logical input key such as `example:knight` identifies equipment. The generated `ModelData.itemModel()` identifies the item definition to apply. Keep the distinction when storing player choices.

- Each limb has one `player/limb/<limb>` item definition. Classic and slim arms share a key. A skin condition and one condition per available slot select independent children of a composite. Disabled branches use `minecraft:empty`. Adding a material adds cases only to the affected selectors. The cape and two optional wing items have separate keys.
- Default item definitions live under `assets/<namespace>/items/player/`. Models and textures live under `models/item/` and `textures/item/` in the same namespace.
- `obfuscate(true)` uses short sequential names. Each build starts separate texture, model and item sequences at `a`. Obfuscation shortens paths and offers no access control.
- `naming(mapper)` supplies one function for all three kinds. `naming(textures, models, items)` supplies them independently in that order. Either overrides `obfuscate`. Use the same allocators as the enclosing pack if you share its namespace.

For example, reserve a directory in each output category.

```java
import io.github.toxicity188.playermodel.PlayerModel;

public final class PackNames {
    public static PlayerModel compile() {
        return PlayerModel.builder()
            .namespace("wardrobe")
            .naming(
                path -> "fabric/" + path,
                path -> "geometry/" + path,
                path -> "outfits/" + path
            )
            .build();
    }
}
```

Functions receive logical paths like `player/<digest>` or `player/<item name>`. Return legal, unique relative paths without a file extension, namespace or atlas prefix. The caller owns mapper state across builds. Use repeatable assignments for repeatable output.

## Merge the entries

`resources()` returns an immutable list of `PackResource` in path order. It excludes `pack.mcmeta`. In an existing pack, retain the owner's metadata and merge every generated entry by its exact slash-separated `path()`, including shared parent models and textures.

- `size()` gives the uncompressed byte count. `bytes()` returns an independent copy.
- `openStream()` gives a new stream at offset zero. Close it after use.
- `writeTo(output)` writes all bytes without flushing or closing the destination.

Check for collisions with other pack producers before writing. PlayerModel can detect conflicting entries only within its own output. ZIP timestamps are controlled by the writer. Stable resource bytes alone do not guarantee identical ZIP hashes.

Keep a finished pack and its snapshot together. After loading the pack, use the [runtime item keys and components](runtime-integration.md) from that snapshot. A renamed file can invalidate both JSON references and item keys.

[All guides](README.md)
