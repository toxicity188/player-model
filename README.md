# PlayerModel

Compile player skins, armor and static Blockbench equipment into modern Minecraft resource-pack entries and immutable per-limb item data. Java 21, MIT. The library has no server or rendering-engine dependency.

![Aegis, Ranger and Arcanist in the Minecraft gallery](verification/evidence/rpg/rpg-front.png)

Open the [editable equipment](test-plugin/src/main/resources/assets/rpg/equipment) in Blockbench. The test plugin uses manual displays for the gallery and BetterModel's `steve` rig for motion checks. See the [Korean verification report](verification/REPORT.md) for the tested versions, source revisions, evidence and remaining gaps.

## Installation

PlayerModel requires **Java 21 or newer**. The Paper test plugin requires Java 25 and is excluded from publication. PlayerModel uses the [MIT License](LICENSE). Keep the [upstream notices](NOTICE) when redistributing the library.

### Maven Central

Use the tag of a published [release](https://github.com/toxicity188/player-model/releases) as the version. These examples use the configured version `1.0.0`. For an unreleased checkout, see [local verification](docs/publishing.md).

```kotlin
repositories {
    mavenCentral()
}
dependencies {
    implementation("io.github.toxicity188:playermodel:1.0.0")
}
```

```xml
<dependency>
    <groupId>io.github.toxicity188</groupId>
    <artifactId>playermodel</artifactId>
    <version>1.0.0</version>
</dependency>
```

### GitHub Packages

Use the same dependency with the following Gradle repositories. Set `GITHUB_ACTOR` to your GitHub login and `GITHUB_TOKEN` to a personal access token (classic) with `read:packages`. In Actions, a workflow with package access can use its built-in token with `packages: read`.

```kotlin
repositories {
    maven("https://maven.pkg.github.com/toxicity188/player-model") {
        credentials {
            username = providers.environmentVariable("GITHUB_ACTOR").orNull
            password = providers.environmentVariable("GITHUB_TOKEN").orNull
        }
        content { includeModule("io.github.toxicity188", "playermodel") }
    }
    mavenCentral()
}
dependencies {
    implementation("io.github.toxicity188:playermodel:1.0.0")
}
```

### Dependencies and shading

Gson 2.15.0 is an API dependency because public methods accept `Gson`. JOML 1.10.9 is a runtime dependency. JetBrains Annotations are compile-only and omitted from both publication formats. If shading Gson, relocate the caller and PlayerModel together so the injection site uses the same Gson class. A server-provided Gson cannot cross a relocated signature. The [consumer fixture](verification/consumer/Consumer.java) runs on Java 21 both from the regular classpath and from a Shadow JAR with PlayerModel and Gson relocated. The built-in [skin](library/src/main/java/io/github/toxicity188/playermodel/skin/SkinPreset.java) and [armor](library/src/main/java/io/github/toxicity188/playermodel/vanilla/ArmorPreset.java) presets are Java code. Relocation needs no preset resource rules. Vanilla equipment definitions and textures still come from `VanillaAssets`.

See the [developer guide](docs/publishing.md) for local installation, header checks, consumer tests and release instructions.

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

### Cape

Use `ModelData cape = model.cape(image);` with a 64×32 or 64×64 image. The separate FIXED item has 372 RGB colors in north, south, east, west, up, down order. Alpha is ignored, including zero alpha, as in BetterModel's RGB preset. Strings, flags and floats are empty. Neither binary overlays nor skin toggles affect it. The pack gains one item definition and one model. Regenerate the pack before using this API.

Attach the top edge at the original `cape_cape` pivot (0, 22.75, 2) in Blockbench units. Dimensions are 10×16×1 scaled by 0.9375. Apply a local Z offset of −1/16 block in BetterModel coordinates when wearing a chestplate. The consumer handles visibility, profile downloads, motion and clearing the display. The 12 limbs and the two elytra attachments are unchanged. See [the migration design](docs/bettermodel-migration.md).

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

## BetterModel 직접 테스트

[로컬 서버 실행 절차](verification/mctest/README.md)에 따라 `./gradlew.bat :test-plugin:runServer --no-configuration-cache`를 실행한다. Paper 26.3-277과 BetterModel 3.8.0을 사용한다. 기본 클라이언트는 26.4다. 26.3 클라이언트라면 시작 전에 `PLAYERMODEL_CLIENT=26.3`을 설정한다. BetterModel의 `player-animation` 모듈을 켠다. 이 서버는 오프라인 모드이므로 루프백에서만 사용한다. 허용 목록에 본인의 닉네임을 추가하고 같은 컴퓨터에서 `127.0.0.1:25584`로 접속한다.

`/pmtest pack`을 실행하고 팩을 수락한다. 채팅에 `SUCCESSFULLY_LOADED`가 나타나면 `/pmtest spawn`을 실행한다. 각 플레이어에게 자신의 모델 한 개만 보인다. 앞쪽 2.5블록을 비워 둔다. 같은 모델에서 스킨, 슬롯, 재질, 애니메이션을 바꿀 수 있다. `info`의 `#` 뒤 값은 현재 트래커를 구분하는 진단값이다.

**기존 태그 13개를 비교하려면** `/pmtest spawn pm_steve`를 실행한다. 원본 steve 계층을 복제해 표시용 자식 본을 붙인다. 망토와 네이티브 머리 아이템은 이 리그에서 사용한다. 기존 `pm_player`는 62개 태그를 쓰는 별도 회귀 리그다. 두 리그 모두 `/pmtest animate`로 재생한다. `/bm play`가 생성하는 플레이어 트래커에는 미리보기 아이템이 연결되지 않는다.

| 명령 | 동작과 예시 |
| --- | --- |
| `/pmtest help` | 전체 문법을 표시한다. |
| `/pmtest list` | 현재 로드된 테스트 리그와 슬롯별 장비 ID를 표시한다. |
| `/pmtest pack` | 검증된 테스트 팩을 추가한다. 리로드 뒤에 다시 실행한다. |
| `/pmtest spawn [model]` | 기존 미리보기를 교체한다. 기본값은 `pm_player`다. |
| `/pmtest skin <player>` | 접속 중인 플레이어의 스킨만 적용한다. 예시로 `/pmtest skin ModelTester`를 사용한다. |
| `/pmtest skin file:<name> [classic\|slim]` | 로컬 PNG를 선택한다. 기본 파일은 `file:classic`과 `file:slim`이다. 사용자 파일은 팔 너비 생략 시 classic을 쓴다. |
| `/pmtest cape <player\|file:name\|clear>` | 프로필 또는 로컬 망토를 적용한다. `file:sample`은 비대칭 비교용이다. 망토 없는 프로필과 clear는 망토를 지운다. |
| `/pmtest head <item\|hand\|clear>` | HEAD 슬롯을 원본 아이템으로 바꾼다. `carved_pumpkin`, `skeleton_skull` 또는 주 손의 아이템 사본을 쓴다. 특수 모델의 glint는 클라이언트에 따라 보이지 않을 수 있다. |
| `/pmtest equip <slot> <asset>` | 해당 슬롯을 기본 재질로 교체한다. `/pmtest equip chest rpg:arcanist` |
| `/pmtest unequip <slot>` | 해당 슬롯만 비운다. `/pmtest unequip legs` |
| `/pmtest texture <slot> <texture\|clear>` | 등록한 재질로 교체하거나 기본값으로 복원한다. `/pmtest texture chest rpg:dusk` |
| `/pmtest dye <slot> <#RRGGBB\|clear>` | 염색 가능한 영역만 바꾼다. `/pmtest dye chest #FF3761` |
| `/pmtest trim <slot> <pattern> <palette>` | 트림을 입힌다. `/pmtest trim chest rpg:filigree gold`로 적용하고 `/pmtest trim chest clear`로 지운다. |
| `/pmtest glint <slot> <true\|false>` | 해당 장비에만 광택을 적용한다. `/pmtest glint chest true` |
| `/pmtest sync` | 자신의 스킨과 착용 장비 4칸을 한 번 읽는다. pm_steve는 망토도 적용한다. 빈 칸은 해제한다. |
| `/pmtest animate <animation>` | 현재 리그의 애니메이션을 반복한다. 두 리그의 stride, salute, twist와 pm_steve의 roll, 망토 전용 flutter를 쓸 수 있다. |
| `/pmtest stop` | 애니메이션을 멈춘다. |
| `/pmtest info` | 리그, 스킨, 재생 상태, 착용 슬롯별 재질·색상·트림·광택을 표시한다. |
| `/pmtest reset` | 같은 트래커에 초기 스킨을 적용하고 모든 장비와 애니메이션을 지운다. |
| `/pmtest remove` | 트래커와 아이템 캐시를 해제한다. 월드 이동과 접속 종료 때도 해제한다. |
| `/pmtest reload` | 외부 입력을 다시 컴파일하고 BetterModel 전체를 리로드한다. 성공하면 모든 미리보기가 닫힌다. 다시 `pack`, `spawn`을 실행한다. |

슬롯은 `head`, `chest`, `legs`, `feet`다. 네임스페이스를 생략하면 `minecraft`를 사용한다. Tab으로 현재 슬롯에 등록된 장비, 착용한 장비의 텍스처와 패턴, 공용 팔레트 및 현재 모델의 애니메이션을 조회한다. 스킨은 Paper 프로필의 `textures.minecraft.net`에서 비동기로 읽는다. 스킨 URL이 없으면 해당 클라이언트 JAR에서 UUID에 맞는 기본 스킨을 선택한다. `sync`는 Paper의 `EQUIPPABLE.assetId`, 염색, 트림, 광택 재정의와 인챈트를 읽는다. pm_steve는 에셋 ID가 없는 머리 아이템을 원본 스택으로 표시한다. 미등록 장비 조합은 오류로 알리고 기존 상태를 유지한다.

다음 순서로 바닐라와 커스텀 장비를 함께 입힌 뒤 움직이는 동안 재질을 교체할 수 있다.

```text
/pmtest pack
/pmtest spawn pm_player
/pmtest equip head rpg:aegis
/pmtest equip chest rpg:arcanist
/pmtest equip legs diamond
/pmtest equip feet gold
/pmtest animate stride
/pmtest texture chest rpg:dusk
/pmtest dye chest #FF3761
/pmtest trim chest rpg:filigree gold
/pmtest glint chest true
/pmtest unequip legs
/pmtest stop
/pmtest equip chest elytra
/pmtest info
/pmtest remove
```

### 망토와 여러 슬롯 조합

팩을 수락한 뒤 실행한다. 탭으로 리그, PNG, 플레이어, 슬롯, 장비, 해당 장비의 텍스처와 트림, 팔레트, 애니메이션을 선택할 수 있다. 망토와 겉날개가 겹치면 망토를 직접 해제한다.

```text
/pmtest spawn pm_steve
/pmtest skin file:slim slim
/pmtest cape file:sample
/pmtest head skeleton_skull
/pmtest equip legs diamond
/pmtest equip feet gold
/pmtest glint feet true
/pmtest equip chest rpg:ranger
/pmtest texture chest rpg:dusk
/pmtest dye chest #247DB8
/pmtest trim chest rpg:filigree gold
/pmtest animate flutter
/pmtest unequip chest
/pmtest stop
/pmtest cape clear
/pmtest equip chest elytra
/pmtest head clear
/pmtest reset
```

### 외부 에셋 추가

경로 기준은 `plugins/PlayerModelTest/player-assets/`다. 이 폴더가 없을 때만 예제 3종과 [테스트 리그](test-plugin/src/main/resources/pm_player.bbmodel)를 복사한다. 신뢰할 수 있는 로컬 파일만 넣는다.

* `skins/blue.png`, `capes/banner.png`처럼 소문자 영숫자, 밑줄, 하이픈으로 이름을 짓는다. 크기는 64×32 또는 64×64다. 기본 파일명은 예약된다. `reload`, `pack`, `spawn pm_steve` 뒤 `/pmtest skin file:blue slim`, `/pmtest cape file:banner`로 적용한다. 같은 팩에서 등록된 파일을 자유롭게 바꿀 수 있다.
* `assets/guild/equipment/heavy/guard.bbmodel`은 `guild:heavy/guard`로 등록된다. [장비 작성 규칙](#authoring-and-coordinates)을 따른다. BBModel만 추가해도 된다. 예를 들어 [knight.bbmodel](examples/assets/example/equipment/knight.bbmodel)을 이 경로에 복사하고 `reload`, `pack`, `spawn` 후 `/pmtest equip chest guild:heavy/guard`를 실행한다.
* `assets/guild/definitions/heavy/guard.json`은 아래와 같은 선택 파일이다. `slot`은 실제 슬롯 하나 또는 네 슬롯을 모두 가진 모델에 한해 `all`을 사용한다. `binding`은 BBModel 텍스처 배열의 0부터 시작하는 인덱스다. 바닐라는 0을 쓴다.
* `image`는 확장자를 제외한 리소스 키다. 아래 예시는 `assets/metal/textures/guard/silver.png`와 `assets/guild/trim_textures/guard/stripe.png`를 읽는다. UV와 크기 비율을 원본에 맞춘다. 트림 마스크는 투명 배경과 [회색조 8단계](#equipment-textures-and-trims)를 사용한다.
* `assets/metal/palettes/sunset.png`에 왼쪽부터 밝은 순으로 8×1 RGB 팔레트를 넣으면 `metal:sunset`을 모든 트림에서 선택할 수 있다.
* 바닐라는 `vanilla/26.4.jar`를 우선하고 없으면 갤러리 캐시 `../26.4.jar`를 읽는다. 수정할 파일만 `vanilla/26.4/assets/minecraft/...`에 원본 경로대로 둔다. 예를 들어 `textures/entity/equipment/humanoid/iron.png`를 덮어쓸 수 있다. 버전이 다르면 디렉터리 이름도 바꾼다. 원본 JAR이나 추출한 이미지를 배포하지 않는다.
* `models/pm_player.bbmodel`을 다른 파일명으로 복사하면 별도 리그로 등록된다. 62개 태그를 유지하고 관절의 애니메이션을 편집한다. 리그에는 표면 큐브가 필요 없다. 게임 안에서 매퍼가 아이템을 채운다.

```json
[
    {"slot":"chest","kind":"texture","key":"metal:silver","binding":0,"image":"metal:guard/silver"},
    {"slot":"chest","kind":"trim","key":"guild:stripe","binding":0,"image":"guild:guard/stripe"}
]
```

### 기존 갤러리 명령

| 명령 | 사용법 |
| --- | --- |
| `/playermodeltest pack` | 기존 수동 갤러리 팩을 적용한다. 두 팩을 함께 쓸 때는 이 팩을 먼저 적용하고 `/pmtest pack`을 추가한다. |
| `/playermodeltest gallery` | 고정 전시 공간을 만들고 RPG 장비 세 벌을 표시한다. 인수를 생략해도 같다. |
| `/playermodeltest pose <scene>` | `/playermodeltest pose ranger_stride`처럼 장면을 고른다. `/playermodeltest ranger_stride`도 같은 동작이다. |
| `/playermodeltest camera <view>` | `front`, `back`, `side`, `angle`, `close` 중에서 선택한다. 예시로 `/playermodeltest camera angle`을 사용한다. |
| `/playermodeltest clear` | 수동 전시 엔티티와 비교용 트래커를 정리한다. `/pmtest` 모델은 별도로 제거한다. |

[장면 목록과 시나리오](verification/mctest/README.md) 및 [통합 검증과 이식 참고](verification/REPORT.md#bettermodel-직접-연동)를 참고한다.
