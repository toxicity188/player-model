# projectmem - player-model

_Last updated: 2026-12-17_

## Project purpose
Compile player skins, armor and static Blockbench equipment into modern Minecraft resource-pack entries and immutable per-limb item data. Java 21, MIT. The library has no server or rendering-engine dependency.

## Recent issues
- [OPEN] #0041 User reports /bm play pm_player twist invisible after /pmtest pack. Investigate BetterModel player tracker vs preview source binding. [test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/integration/PlayerTag.java] (open)
- [DONE] #0054 JDK 21 Javadoc constant-values.html lists internal constants even when enclosing types use @hidden. Check field-level tags for CustomModelDataLayout, AssetReader and PackBuilder. (fixed)
- [DONE] #0053 Generated Javadoc lists EquipmentGeometry.UV and EquipmentGeometry.Batch despite the enclosing type being @hidden and @ApiStatus.Internal. The guide and BetterModel exclude both. [library/src/main/java/io/github/toxicity188/playermodel/equipment/EquipmentGeometry.java:34] (fixed)
- [DONE] #0052 Single original cape bone received the chest offset but BetterModel 3.8.0 did not send idle transform. CapeComparison.java:46 failed. (fixed)
- [DONE] #0051 Composite migration breaks legacy selector, CMD and display assertions. Initial compile missing Locale import in Skins. (fixed)
- [DONE] #0050 Pre-release README build badge and GitHub Actions workflow URL both return HTTP 404 for public requests. Avoid a broken badge or implying remote CI passed. [README.md:8] (fixed)
- [DONE] #0049 Pre-release docs audit found PlayerModel.cape Javadoc @since 1.1.0 differs from project_version=1.0.0. Verify coverage of version tags against local artifact. [library/src/main/java/io/github/toxicity188/playermodel/PlayerModel.java:140] (fixed)
- [DONE] #0048 Explicit glint=true on native skeleton skull produced no visible difference in MCTest at y=170. Test HEAD on a compiled helmet and document client special rendering. [verification/CapeComparison.java] (fixed)
- [DONE] #0047 Extended MCTest integration exceeded Paper command pacing at /pmtest texture chest rpg:dusk. Keep normal server limits. [verification/mctest/control.mjs] (fixed)
- [DONE] #0046 MCTest chest-side cape at same position as bare-side until flutter starts. Check idle transformation dirtiness after itemMapping. [test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/integration/PlayerTag.java] (fixed)
- [DONE] #0045 Legacy steve DummyTracker renders the supplied skin without cape in old-back.png. Check Profiled.skinParts and ModelProfileSkin. [test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/Reference.java] (fixed)
- ...and 43 older fixed issues not shown (`pjm search`, or `get_issue(issue_id)` via MCP)

## Decisions
- ...8 earlier decisions not shown (`pjm search`, or `search_events(query)` via MCP)
- Default to short minecraft identifiers across item JSON, references and CMD using one per-build policy. Keep canonical keys and support omitMinecraftNamespace(false) for old pack bytes. Export raw vanilla paths as a validated in-memory snapshot without writing editable directories.
- Match BetterModel v3 PackObfuscator.Order exactly (k,m,n,l and least-significant digit first). Use separate per-build path spaces and shared external naming functions for same-namespace merges. Keep logical selectors and default paths.
- Collect distinct equipment material bindings per geometry batch before writing. Emit a geometry-only parent only for multiple distinct bindings, preserve single-use models and compare inherited models against original flat pack fingerprints.
- Skin test measured 992,055 bytes flat, 1,259,271 bytes with separate parents, and 963,956 bytes reusing opaque models as parents. Use opaque as parent for translucent pixels and leave binary overlays flat.
- Use explicit RotationMode.LEGACY by default for every client, with opt-in FREE. Keep the existing BetterModel cover solver. Apply group rotations in canonical DisplayContext order, default FIXED, compensating left-hand Y/Z. Validate explicit target against the asset ID and infer trim layout from...
- The 26.3/26.4 gallery explicitly requests FREE to keep its native XYZ comparison. Client version no longer selects an emission mode.
- CubeRotationGroups from BetterModel v3 97db4856 applies to LEGACY on any client. Preserve double precision, bounds checks, bounded search and author order.
- Use BetterModel 3.8.0 public ModelAssetsEvent (PLAYER) and reload events for /pmtest. Keep the manual gallery independent. Bind 12 skin, 48 slot and two wing tags to cached items by RenderSource identity, refreshed with TrackerUpdateAction.itemMapping().
- Use one Vanniktech 0.37.0 Java publication in library for verification, Maven Central and GitHub Packages. Keep Gson API, JOML runtime and annotations compile-only. Isolate release targets in separate jobs and enable signing for Central only. [library/build.gradle.kts]
- Keep cape independent of PlayerLimb and Wing. Encode 372 RGB colors from 64x32 or 64x64. BetterModel owns cape visibility, download and offsets. Use the 3.8.0 steve renderer copy with slot children in tests only.
- Use one limb item with a skin gate, slim gate, independent per-limb slot gates, selectors and nonoverlapping dye/trim prefixes before pixel colors. Keep cape and wings separate. Target 2.0.0-SNAPSHOT for incompatible changes.
- Redesign the three RPG examples for Java desktop with roughly one pixel per model unit on 128×128 atlases, vanilla lighting and cutouts. Keep the 12 rigid joints, slot bindings, embedded base and fixed detail, with dusk and filigree on binding 0.
- User deferred Paper 26.4 because BetterModel cannot load there. Use 26.3.build.+ for the API, Paper 26.3 with automatic build selection, gallery263 and ViaVersion. Keep MCTest Loom at 1.19-SNAPSHOT. Exclude Paper and Loom from Renovate.
- Keep the 14 documented PlayerModel 2.0.0 top-level types and both public builders stable. Rename only internal compilation types in place, including nested EquipmentCompiler, EquipmentDefinition, PackNaming and SlotLayout. BetterModel v3-dev d830b57d uses only the documented API.
- Keep constants with the type owning each unit or format. Distinguish skin pixel scale, texture dimensions, item UV extent and block units. Share CMD offsets and palette size across writers and readers. Preserve literal face and pivot tables and numeric types.

## Notes
- gotcha: BetterModel 3.8.0 Commands.kt:278 /bm play calls limb.getOrCreate(player.wrap()) on a player EntityTracker. PlayerTag.java:115 only resolves cached Preview DummyTracker sources. pm_player has no cubes and unbound tags return air. Successful pack delivery cannot bind a player.
- New feature: Add test command [test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/GalleryPlugin.java]
- PlayerModel 1.0.0 publication verified with 34 tests, 53 header-only edits, POM and Gradle metadata Java 21 consumers (regular and Shadow), local GPG verification of 5 signatures, stable tag checks and two remote task dry runs. Use :library:publishAllPublicationsToVerificationRepository. No...
- New feature: Add license header [library/src/main/java/io/github/toxicity188/playermodel/PlayerModel.java]
- gotcha: PlayerModel.cape is present in the local 1.0.0 verification JAR but its Javadoc says @since 1.1.0. Document checkout behavior separately from released availability. [library/src/main/java/io/github/toxicity188/playermodel/PlayerModel.java:140]
- English developer guides cover 9 topics. Gallery commands moved to verification/gallery.md. Verified 13 Java examples on JDK 21.0.8, offline examples, 251 local references, 4 badge SVGs and 35 tests with client JARs. Update pre-release and local build badges when published. [docs/README.md]
- 2.0.0-SNAPSHOT composite verification in verification/REPORT.md. 35 tests, 13 Java examples, metadata/POM and Shadow consumers passed. MCTest steve 15 displays, pm_player 16, 15 baseline crops identical. Use the new pm_player.bbmodel in existing test directories.
- PlayerModel 2.0.0 reference armor review in verification/REPORT.md. Aegis 25 cubes, Ranger 25, Arcanist 30. All 128×128. MCTest 26.4 passed 15 motion scenes and the gallery ZIP measured 4,007,920 B. All 37 tests passed with three client JARs. Compiled 13 Java examples against Central 2.0.0 and...
- Internal rename verified against Central 2.0.0 and 0b12947. All 7,980 resources and 5,841 ModelData records matched. 37 tests, 13 bytecode-identical consumer examples, Javadoc, licensing, POM and metadata consumers passed. Only internal VanillaAssets.compile and the generic CompiledParts... [verification/REPORT.md:3]
- Added the repository skill playermodel-naming for Java type roles, CMD offsets, method names and compatibility checks. The skill validator and all four local links passed. [.agents/skills/playermodel-naming/SKILL.md]

## Key files
- `verification/REPORT.md`
- `library/src/main/java/io/github/toxicity188/playermodel/PlayerModel.java`
- `README.md`
- `library/build.gradle.kts`
- `test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/integration/PlayerTag.java`
- `skin.json`
- `test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/Reference.java`
- `test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/GalleryPlugin.java`
- `library/src/main/java/io/github/toxicity188/playermodel/pack/Pack.java`
- `library/src/main/java/io/github/toxicity188/playermodel/equipment/Equipment.java`
- `1.21.4/26.3/26.4`
- `26.3/26.4`
- `library/src/main/java/io/github/toxicity188/playermodel/model/DisplayContext.java`
- `test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/integration/Preview.java`
- `test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/integration/PlayerState.java`
- `test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/integration/PackBridge.java`
- `docs/publishing.md`
- `gradle/libs.versions.toml`
- `.github/workflows/build.yml`
- `constant-values.html`

## Open questions
- None logged yet.
