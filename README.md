# PlayerModel

Compile player skins, armor and static Blockbench equipment into modern Minecraft resource-pack entries and immutable per-limb item data. Java 21, MIT. The library has no server or rendering-engine dependency.

![Aegis, Ranger and Arcanist in the Minecraft gallery](verification/evidence/rpg/rpg-front.png)

Open the [editable equipment](test-plugin/src/main/resources/assets/rpg/equipment) in Blockbench. The test plugin uses manual displays for the gallery and BetterModel's `steve` rig for motion checks. See the [Korean verification report](verification/REPORT.md) for the tested versions, source revisions, evidence and remaining gaps.

## Build and consume

Use JDK 25 to run the included Gradle 9.9.4 wrapper. Install JDK 21 for the library and its tests. The two root subprojects are `library` and `test-plugin`.

```sh
bash gradlew clean test check build :library:javadoc :test-plugin:build
bash gradlew :library:publishLibraryPublicationToVerificationRepository
node verification/consumer/verify.mjs
```

On Windows use `./gradlew.bat` instead of `bash gradlew`. The local Maven repository is `library/build/repository`. For a separate Gradle project use the following Kotlin DSL, replacing the path with your own. No external release is implied.

```kotlin
repositories {
    maven { url = uri("/path/to/player-model/library/build/repository") }
    mavenCentral()
}
dependencies {
    implementation("io.github.toxicity188:playermodel:1.0.0")
}
```

Gson 2.15.0 is an API dependency because public methods accept `Gson`. JOML 1.10.9 remains a runtime dependency. If shading Gson, relocate the caller and PlayerModel together so the injection site uses the same Gson class. A server-provided Gson cannot cross a relocated signature. The [consumer fixture](verification/consumer/Consumer.java) runs on Java 21 both from the regular classpath and from a Shadow JAR with PlayerModel and Gson relocated. The built-in [skin](library/src/main/java/io/github/toxicity188/playermodel/skin/SkinPreset.java) and [armor](library/src/main/java/io/github/toxicity188/playermodel/vanilla/ArmorPreset.java) presets are Java code. Relocation needs no preset resource rules. Vanilla equipment definitions and textures still come from `VanillaAssets`.

Add `--download` to the verification command to exercise actual Mojang acquisition. CI runs without game assets. For optional client tests, put official jars named `1.21.4.jar`, `26.3.jar` and `26.4.jar` in one directory and run `./gradlew :library:test -PclientDir=/path/to/clients`.

## Package migration

This refactor breaks source and binary compatibility with the previous flat package. Update imports and recompile consumers, including code that only calls methods whose return types moved. The Maven coordinates and the entry point `io.github.toxicity188.playermodel.PlayerModel` stay the same.

The following packages are relative to `io.github.toxicity188.playermodel`.

| Package | Public types |
| --- | --- |
| model | CompiledParts, DisplayContext, ModelData, PlayerLimb, RotationMode, Wing |
| skin | SkinLayer, SkinType |
| equipment | EquipmentData, EquipmentSlot |
| pack | PackResource, ResourceKey |
| vanilla | VanillaAssets |

Compiler classes, Blockbench records and input readers marked `@ApiStatus.Internal` are implementation details. The package migration preserves limb order and custom model data indices. Existing builders now default to `LEGACY`. To retain the previous 26.3 and 26.4 output, select [`RotationMode.FREE`](#free-cube-rotations).

## Quick start

```java
import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.model.DisplayContext;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.model.RotationMode;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import io.github.toxicity188.playermodel.skin.SkinType;
import io.github.toxicity188.playermodel.vanilla.VanillaAssets;
import java.nio.file.Path;
import java.util.Set;
import javax.imageio.ImageIO;

// During reload
var assets = VanillaAssets.fromJar("26.4", Path.of("26.4.jar"));
var model = PlayerModel.builder()
    .namespace("bettermodel")
    .vanillaAssets(assets)
    .rotationMode(RotationMode.LEGACY) // Default
    .displayContexts(DisplayContext.FIXED, DisplayContext.HEAD) // Default is FIXED alone
    .equipmentDirectory(Path.of("examples"))
    .build();
for (var resource : model.resources()) {
    pack.add(resource.path(), resource.bytes()); // Consumer-owned pack
}

// On a skin change
var image = ImageIO.read(Path.of("skin.png").toFile());
var skin = model.skin(image, SkinType.SLIM);
var head = skin.part(PlayerLimb.HEAD);
var noLayers = model.skin(image, SkinType.CLASSIC, Set.of());

// On an equipment change
var chest = model.equipment(EquipmentData.builder()
    .slot(EquipmentSlot.CHEST)
    .asset(ResourceKey.of("example", "knight"))
    .color(0xAA3311)
    .build());
var boots = model.equipment(EquipmentData.builder()
    .asset(ResourceKey.parse("minecraft:leather"))
    .slot(EquipmentSlot.FEET)
    .trim(ResourceKey.parse("sentry"), ResourceKey.parse("gold"))
    .build());
```

Omit vanilla assets and directories for skin-only use. Register in-memory models with `equipment(key, bytes)` or `equipment(key, stream)`. Bytes are copied immediately and the caller closes the stream. Use `VanillaAssets.download(version, cache)` explicitly to resolve exact metadata, validate the SHA-1 and size, and install a verified jar atomically. This checks remote metadata even for cache hits. Use `fromJar` for offline builds. An optional download failure can be logged by the caller before proceeding without that source. Invalid explicit inputs fail compilation. Inspect the exception and its cause.

Build off the tick thread. Builders are mutable. Each build snapshots its inputs. Publish the completed model atomically with its matching pack. Callers own player state, scheduling and delivery. No runtime selection parses a model, decodes textures or accesses the network.

### Injection and vanilla extraction

```java
// On a reload worker with caller-owned Gson and java.net.http.HttpClient
var source = VanillaAssets.download("26.4", cacheDirectory, gson, httpClient);
var model = PlayerModel.builder()
    .gson(gson)
    .targetVersion(source.version())
    .vanillaAssets(source)
    .build();

// Optional access to original files, independent of generated pack paths
var originals = source.extract();
var leather = originals.get("assets/minecraft/equipment/leather.json");
if (leather != null) leather.writeTo(destination);
```

Use an HTTP client with redirects disabled. The caller keeps ownership. The two-argument download creates and closes its own client. The downloader consults the exact manifest entry and checks metadata and client SHA-1 before atomically replacing the cached JAR. Use `fromJar` or `of(version, files)` for zero network access. A local archive's `version.json`, when present, must match the declared version.

The client ID identifies the source and cache entry. It starts with an ASCII letter or digit and can also contain dots, underscores and hyphens. An explicit `targetVersion(id)` checks that the vanilla source matches. Omit it to use the source's own ID. Equipment definitions and palette paths determine extraction. Neither the ID nor the asset layout selects a rotation mode. Successful download alone does not establish schema compatibility.

`extract()` returns an immutable map in original path order. It reads the supported humanoid, leggings and wing assets, including trim masks and palettes. It validates the selection before returning and never writes files. Each call and each build reads its own snapshot. Skip extraction when only compiling. `PackResource.size()` reports bytes. `openStream()` starts at offset zero. `writeTo(output)` leaves the destination open and unflushed. See the [external asset layout proposal](docs/external-assets.md) for future editing and migration options.

The compiler and downloader each derive a Gson configuration from their argument. Omit injection to use built-in defaults. Field names, strict JSON limits, Blockbench number checks and generated geometry literals follow the file schemas. Use compatible adapters. Pretty printing changes pack bytes and content hashes.

**Wire format change.** The default shortens only `minecraft:` identifiers in JSON and CMD. `ResourceKey.parse("iron").toString()` remains `minecraft:iron`. Use `key.format(true)` for the short wire value. Rebuild the pack and refresh all item data together, or use `.omitMinecraftNamespace(false)` with the default Gson for previous bytes and strings.

## Pack and item contract

| Client | Resource format | Compatible rotation modes | Evidence |
| --- | --- | --- | --- |
| 1.21.4 | 46 | LEGACY | Official JAR regression tests |
| [1.21.6](https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-6) | 63 | LEGACY. Single-axis angles now span −45° to +45° continuously. | Release notes |
| [1.21.9](https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-9) | 69.0 | LEGACY. Adds `on_shelf`. | Release notes |
| [1.21.11](https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-11) | 75.0 | LEGACY, FREE. Adds multi-axis elements. | Release notes and offline JAR compilation |
| 26.2 | 88.0 | LEGACY, FREE | Offline JAR compilation |
| 26.3 | 97.1 | LEGACY, FREE | Official JAR regression tests |
| 26.4 | 104.0 | LEGACY, FREE | Official JAR regression tests and MCTest |

Choose the format and rotation mode for the consuming client, including when ViaVersion bridges a different server version. The table distinguishes client capabilities from tested asset layouts. Supply your own `pack.mcmeta`. For 26.4 use `{"pack":{"description":"PlayerModel","min_format":[104,0],"max_format":[104,0]}}`. Use `pack_format: 46` on 1.21.4. By default, files under `assets/<namespace>/items/player` select content under `models/item` and `textures/item`. Assets use canonical namespace and path identity, with bare paths defaulting to minecraft.

### Shared item models

Equipment batches with multiple distinct texture bindings share one geometry model. It owns the elements and any display rotations. Each child supplies `parent` and `textures`, including the particle texture. Trim masks share the geometry left after selecting their faces and assigning tint index zero. Single-use geometry stays inline. Translucent skin pixels inherit the opaque pixel model and override its textures.

Include every entry from `resources()`, including parents that no item references directly. This changes model paths, JSON and pack hashes. Rebuild the pack and use the matching item data. Equipment IDs and CMD layouts are unchanged. [Measurements and client checks](verification/REPORT.md) cover all three format profiles.

### Resource path obfuscation

`PlayerModel.builder().obfuscate(true)` enables independent texture, model and item sequences. Each build starts at `textures/item/a.png`, `models/item/a.json` and `items/a.json`. The atlas prefix stays in place. The order matches [BetterModel v3](https://github.com/toxicity188/BetterModel/blob/97db4856a3aaaa2000b4e99cfc8ea32dd2334a0f/api/src/main/java/kr/toxicity/model/api/pack/PackObfuscator.java), including `k, m, n, l, o` and low digits first (`9`, `ab`, `bb`). The default is off.

PNG and model bytes still use SHA-256 for deduplication. Equipment IDs, CMD selectors and `omitMinecraftNamespace` keep their meanings. Adding assets can renumber paths. Refresh `ModelData.itemModel()` with the matching pack.

Use a dedicated namespace for independent builds. When merging into BetterModel's namespace, pass the pack owner's existing allocators in this order.

```java
builder.namespace("bettermodel")
    .naming(textures::obfuscate, models::obfuscate, items::obfuscate);
```

Both `naming(mapper)` and the three-function overload override the built-in sequence. Each mapper receives `player/<digest>` or `player/<item name>` and returns a unique relative path without the extension or atlas prefix. The caller owns external state. Use the same initial allocation order for repeatable builds. PlayerModel detects conflicts inside its own output and cannot see entries already written by other pack producers.

Use a separate FIXED item display for each occupied skin or equipment part. Bind `ModelData.itemModel()` and replace **all four** CMD lists, including empty ones. Colors are unsigned 24-bit RGB. Apply native glint to the desired equipment display only. `part(limb)` returns null for missing geometry. Clear previously occupied displays when applying `CompiledParts.EMPTY`. Unknown slot and asset pairs throw from `equipment(data)`. Use `findEquipment(EquipmentData.of(asset, slot))` for a nullable lookup. Invalid variants, trims or palettes on registered pairs still throw. Discover available options through `equipmentSlots()`, `textures(asset, slot)`, `trims(asset, slot)` and `trimPalettes()`. These snapshots are immutable. The implicit original texture has no variant key. See [the Paper adapter](test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/GalleryPlugin.java).

### Equipment textures and trims

Vanilla presets and Blockbench supply the same slot-local geometry, ordered texture layers and optional trim masks. A geometry batch preserves each limb's face bindings, normalized UVs and rotations. Wings stay separate. Register PNGs before `build()` in any order. The builder copies the inputs. Switch registered combinations at runtime with `equipment(...)`.

```java
var knight = ResourceKey.parse("example:knight");
var jade = ResourceKey.parse("example:jade");
var border = ResourceKey.parse("example:border");
var copper = ResourceKey.parse("example:copper");
var model = PlayerModel.builder()
    .equipmentDirectory(Path.of("examples"))
    .texture(knight, EquipmentSlot.CHEST, jade, 0, Files.readAllBytes(Path.of("jade.png")))
    .trimTexture(knight, EquipmentSlot.CHEST, border, 0, Files.readAllBytes(Path.of("border.png")))
    .trimPalette(copper, List.of(0xFFEADD, 0xFFD0AD, 0xECA378, 0xD17E52,
        0xA75D3D, 0x7D432D, 0x532C21, 0x321815))
    .build();
var selection = EquipmentData.builder(knight, EquipmentSlot.CHEST);
var original = model.equipment(selection.build());
var recolored = model.equipment(selection.texture(jade).build());
var trimmed = model.equipment(selection.trim(border, copper).build());
var reset = selection.clearTexture().clearColor().clearTrim().build();
```

* Use the zero-based index in the BBModel `textures` array. Repeat a variant or pattern key with different indices to cover more bindings. Omitted bindings keep their original textures and receive no overlay. For vanilla armor and wings use binding 0 on a 64×32 UV grid. Variants replace the first layer and preserve the remaining layers and dye defaults.
* Match the UV aspect ratio and layout of each binding. Higher-resolution PNGs work. The compiler checks dimensions and binding use, but cannot check artwork alignment. A trim PNG copies the face UVs and rotations, including on faces without dye. Transparent pixels stay transparent. For injected and Blockbench masks, use eight grayscale bands from 224–255 (first color) down to 0–31 (last color).
* To author an optional mask in Blockbench, name a texture `trim.0.border.png` for binding 0 and pattern `example:border` in the asset's namespace. Leave it unassigned to faces. It applies to slots using that binding. Keep the original array indices, including mask entries. External masks require no authored mask. Duplicate assignments to the same pattern or variant and binding fail.
* Register a palette once for all equipment or use palettes from `vanillaAssets`. A missing selection uses the default texture. Unknown explicit variants, patterns and palettes throw. New images require a matching pack build. Changing the selected variant, dye, pattern or palette does not.
* CMD strings use asset at 0, trim pattern at 1 and texture variant at 2. Without a variant the original one- or two-string layout stays intact. A variant without trim uses an empty string at 1. The five-argument `EquipmentData` constructor remains available. Record patterns and code inspecting record components must account for the sixth component, `texture`.

### Migration from DynamicUV and BetterModel

* Replace manual UVModel construction, index shifting and UVModel.write with `skin(image, type[, enabledLayers])`. Provide a 64×64 image or a legacy 64×32 image. Legacy conversion mirrors each four-pixel column group to the opposite limb. Classic arms use four pixels, slim arms three. Head inflation is 0.5 model pixels per side, other overlays 0.25.
* Skin colors start at zero, first the opaque base then the overlay. Each face iterates U outside V in north, south, east, west, up, down order, omitting internal faces. Overlay floats start at zero and encode round(alpha / 255 × 2). The default uses transparent, half-alpha and opaque pixels. `binaryOverlays(true)` uses a flag per pixel instead, true for any nonzero alpha. Disabled regions retain indices.
* BetterModel previously prefixed nine armor colors to selected limbs. Do not add an offset now. Bind the separate results at the same joint. Recompile when changing the binary alpha mode or adding assets. Replacing a player's pixels, switching overlays, selecting compiled equipment or changing its dye/trim uses the same pack.

### Migration from ArmorModel

* Replace resource enum lookup with an asset and slot. The Java presets preserve the geometry and UVs of the ten ArmorModel templates. The helmet maps to HEAD. Chest uses chest, waist and upper arms. Leggings use hip, upper legs and the #1 sections of both forelegs. Feet use the #0 sections of both forelegs. BetterModel previously selected the entire mixed foreleg template from boots. Splitting the two materials allows independent leggings and boots. No separate vanilla forearm is generated.
* Equipment strings contain the full asset key and optional pattern and variant keys. Colors hold dye at 0 and the eight palette entries at 1–8 in source order. Unused entries default to white. Extra independent layer defaults start at 9. A selected dye replaces all dyeable layers. Non-dyeable overlays ignore the color. The selected texture variant identifies the armor material, or the asset key when no variant is selected. A matching trim material uses its `_darker` palette if available. Unsupported custom trims throw.
* Each model binds only the numbered textures used by its faces. The first used binding supplies the particle texture. Rebuild packs containing multi-texture equipment because their content-addressed model paths may change. Item keys and CMD indices stay the same.
* Supply existing texture pairs with `VanillaAssets.of(version, files)` using a map of relative paths to byte arrays. For an old `knight` pair use `assets/example/equipment/knight.json` with the definition below, and put PNGs at `assets/example/textures/entity/equipment/{humanoid,humanoid_leggings}/knight.png`. Then select `example:knight`. Use `textures/trims/entity/{humanoid,humanoid_leggings}/<pattern>.png` for masks.
* Put each 8×1 material palette under `textures/palettes/trim/` or `textures/trims/color_palettes/` relative to `assets/<namespace>/`. Defining the same material ID twice fails extraction. The compiler looks under `assets/minecraft/textures/` for `palettes/trim_base.png` first and then `trims/color_palettes/trim_palette.png`. With no base palette it uses eight grayscale bands.

```json
{"layers":{
  "humanoid":[{"texture":"example:knight","dyeable":{"color_when_undyed":16777215}}],
  "humanoid_leggings":[{"texture":"example:knight"}]
}}
```

### Free cube rotations

`LEGACY` is the default for every source. BetterModel's `CubeRotationGroups` algorithm factors each accumulated cube orientation into a shared display rotation and a single-axis element rotation of 0°, ±22.5° or ±45°. It tests the inverse-transformed center and inflated dimensions against item bounds before grouping. It searches each slot and limb independently. Ties favor identity and existing orientations. The compiler preserves outliner order within a group and emits groups in order of first use.

The compiler starts with a greedy cover and searches for a smaller cover by connected component. It limits exact search to components with at most 256 distinct sets of feasible placements and 50,000 visited states per limb per slot. Larger inputs retain a valid cover without a minimum-size guarantee.

`displayContexts(...)` replaces the default `FIXED` selection. Choose every context where the model needs its group rotation. The compiler copies the selection, removes duplicates and serializes in enum order. Empty selections and `NONE` are rejected because `NONE` bypasses model transforms. Select `ON_SHELF` only for clients that support it. Minecraft can inherit the right-hand transform when the left one is missing. Select both hands explicitly to get the Y and Z sign correction for the left hand.

```java
var hands = PlayerModel.builder()
    .displayContexts(
        DisplayContext.FIXED,
        DisplayContext.THIRD_PERSON_LEFT_HAND,
        DisplayContext.THIRD_PERSON_RIGHT_HAND
    )
    .equipmentDirectory(Path.of("examples"))
    .build();
var nativeAngles = PlayerModel.builder()
    .rotationMode(RotationMode.FREE)
    .equipmentDirectory(Path.of("examples"))
    .build();
```

`FREE` writes the element's `x`, `y` and `z` angles directly. Minecraft applies X, then Y, then Z. This mode requires multi-axis support even if the source JAR is older. The compiler omits `display` for FREE and for identity groups. Changing mode or contexts can change model hashes and directional shading. Rebuild the matching pack. Item keys and CMD indices keep their existing layout.

### Authoring and coordinates

Open [template.bbmodel](examples/template.bbmodel) or the [knight example](examples/assets/example/equipment/knight.bbmodel). Rebuild both with Node 24 using `node verification/template.mjs`. Keep the reference group excluded from export. Save authored files below `assets/<namespace>/equipment/<path>.bbmodel`. The filename path defines the logical asset, including nested directories. Duplicate asset and slot pairs fail. Slots may target any limb, and one limb can receive multiple slots.

```text
helmet / ph_head
helmet / ph_dyed_jewel / gem
chestplate / pc_chest
chestplate / dyed_pc_cloth
chestplate / pla_left_arm / plfa_left_forearm / dyed_cuff
leggings / phip_hip
boots / plfl_left_foreleg
```

Keep the root names exactly `helmet`, `chestplate`, `leggings` and `boots`. Below a slot, name groups with BetterModel bone tags followed by an underscore and a descriptive name. The compiler reads leading tags case-insensitively, stops at the first ordinary word and reserves the last word as the name. For example, `pc_plate_ph` binds to the chest. The table below lists the values of `PlayerLimb.tag()`.

* An untagged group inherits its parent's limb. A nested limb tag switches only that subtree. Folders above the first tag are allowed. Exact legacy names such as `head` or `left_arm` still bind an unassigned group.
* Groups targeting the same limb in a slot share one part. In the example, the chest rim keeps its original texture and the cloth takes the dye. Both `dyed_pc_cloth` and `pc_dyed_cloth` work. The `dyed` prefix or a standalone `dyed` group tints all descendants, even across limb changes. The default dye is white.
* Two different limb tags in one prefix (`ph_pc_mask`) or an exported cube without a limb fail compilation. Split geometry at joints by hand. Tags apply to groups only.

Use static Blockbench 4.x inline groups or 5.x UUID groups. Set explicit face UVs and texture indices. Use embedded PNGs or relative PNGs next to or below the model file. Rotations use degrees, face rotations use quarter turns. Visibility and export default to true. Animations are ignored. Meshes, IK elements, procedural geometry, texture URLs, parent paths, link escapes and unsupported elements are rejected. JSON and individual images are limited to 8 MiB, nesting to 128, images to 2048×2048, masks to 512×512 and textures to 128 per file. Keep local item bounds inside [-16,32]. Explicit inputs should come from trusted pack authors.

Use the supplied Blockbench world coordinates, with feet at y=0. Group origins control rotation, and the canonical limb pivot is subtracted after parent transforms. FIXED at yaw 0 faces world +Z. In world blocks use (-x,y,-z)/16, unit scale and no extra rotation. Positions are taken from the pinned BetterModel steve fixture. Use the same pivots for slim and classic.

| Joint | Bone tags in joint order | Blockbench X | Y | Z |
| --- | --- | --- | --- | --- |
| Head, chest, waist, hip | `ph`, `pc`, `pw`, `phip` | 0 | 22.5, 18.75, 15, 11.25 | 0 |
| Left, right arm | `pla`, `pra` | -5, 5 | 22 | 0 |
| Left, right forearm | `plfa`, `prfa` | -5, 5 | 16.5 | 0 |
| Left, right leg | `pll`, `prl` | -1.875, 1.875 | 11.25 | 0 |
| Left, right foreleg | `plfl`, `prfl` | -1.875, 1.875 | 5.625 | 0 |

Select `minecraft:elytra` in CHEST. Read `wings()` separately. In display space use (±4.6875,22.5,-1.875)/16 for left (+) and right (-), uniform scale 0.9375 and rotation Rz(±15°) Rx(15°). Use ±65° roll for the spread demonstration. Apply parent transforms in the consumer. Native head and skull transforms are demonstrated in the plugin.

## Reproduce the gallery

Follow [the MCTest guide](verification/mctest/README.md). The run task uses Paper 26.3 build 277 with [BetterModel 3.8.0](https://github.com/toxicity188/BetterModel/releases/tag/3.8.0) and [ViaVersion 5.13.0](https://github.com/ViaVersion/ViaVersion/releases/tag/5.13.0) for the 26.4 client. See [NOTICE](NOTICE) for attributions. Do not redistribute downloaded clients or extracted vanilla assets.
