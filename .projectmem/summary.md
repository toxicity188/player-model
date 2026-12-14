# projectmem - player-model

_Last updated: 2026-12-14_

## Project purpose
Compile player skins, armor and static Blockbench equipment into modern Minecraft resource-pack entries and immutable per-limb item data. Java 21, MIT. The library has no server or rendering-engine dependency.

## Recent issues
- [OPEN] #0041 User reports /bm play pm_player twist invisible after /pmtest pack. Investigate BetterModel player tracker vs preview source binding. [test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/integration/PlayerTag.java] (open)
- [DONE] #0043 Vanniktech plainJavadocJar bypasses tasks.withType<Jar>(). META-INF/LICENSE and NOTICE are missing from the local Javadoc JAR. [library/build.gradle.kts] (fixed)
- [DONE] #0042 Vanniktech JavaLibrary(JavadocJar.Javadoc()) publishes the Javadoc JAR but the generated .module lacks javadocElements, losing the previous Gradle documentation variant. [library/build.gradle.kts] (fixed)
- [DONE] #0040 BetterModel 3.8.0 BetterModelEventBusImpl.BusManager.invoke removes throwing listeners. Duplicate ModelAssetsEvent IDs must not escape handler or break later reloads. [test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/integration/PackBridge.java] (fixed)
- [DONE] #0039 IDE marks both ArmorTrim key() calls for removal in Paper. Use registry lookup. Clean new nullability warnings. [test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/integration/PlayerState.java:58] (fixed)
- [DONE] #0038 MCTest pm-initial and pm-first show black half-buried dummy in gallery. Spectator camera feet below floor at y=99.38. [test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/integration/Preview.java] (fixed)
- [DONE] #0037 Rig conversion counted player_root as a limb (80 groups vs 75). Keep root as an untagged transform only. (fixed)
- [DONE] #0036 Javadoc reports no main description for DisplayContext.key() and leftHand(). [library/src/main/java/io/github/toxicity188/playermodel/model/DisplayContext.java:39] (fixed)
- [DONE] #0035 Investigate version-gated rotations, vanilla asset extraction and FIXED-only display transforms in Pack. (fixed)
- [DONE] #0034 Writing textures grouped by equipment batch changed 97 obfuscated PNG assignments in the merged pack. Preserve first registration order to keep the atlas stable. [library/src/main/java/io/github/toxicity188/playermodel/equipment/Equipment.java] (fixed)
- [DONE] #0033 Measure repeated model geometry serialization and validate parent inheritance for static equipment, trims and skin pixel models. (fixed)
- ...and 32 older fixed issues not shown (`pjm search`, or `get_issue(issue_id)` via MCP)

## Decisions
- ...2 earlier decisions not shown (`pjm search`, or `search_events(query)` via MCP)
- Use the 12 BetterModel v3 BoneTags and case-insensitive leading underscore tokens in Blockbench. Keep exact legacy limb names and standalone dyed. A distinct limb in the same prefix fails, a nested tag switches attachment without resetting transforms. Combine by slot and limb.
- Replace built-in preset lookups with package-private Java skin UV layouts and armor geometry. Keep DynamicUV face order, ArmorModel inner/outer order, asymmetric pivots and UVs, and original integer versus decimal JSON numbers. Build fresh output per compilation.
- Compile armor from limb and wing Geometry, ordered Texture layers and optional TrimTexture masks. Index overrides by asset, slot and face texture number. Keep CMD strings 0 and 1 and add string 2 only for registered variants. Reserve BBModel texture names trim.<index>.<pattern>.png in the asset...
- Use BetterModel 3.8.0 steve roll in the test plugin only. Create a separate ModelRenderer with the original bone hierarchy and animations, attach PlayerModel skin and armor to a single DummyTracker, and compare joint positions during motion.
- After user approval, remove synthetic gallery skin and old knight demos. Use Blockbench Java Wide and Slim templates in classic, slim and skins, local client Steve/Alex for portraits, and Steve with and without overlays. Keep library regression tests.
- Use the selected texture variant as the armor material for matching a darker trim, falling back to the asset ID only without a variant. Keep model paths SHA-256 based and CMD tint indices outside geometry cache keys.
- Default to short minecraft identifiers across item JSON, references and CMD using one per-build policy. Keep canonical keys and support omitMinecraftNamespace(false) for old pack bytes. Export raw vanilla paths as a validated in-memory snapshot without writing editable directories.
- Match BetterModel v3 PackObfuscator.Order exactly (k,m,n,l and least-significant digit first). Use separate per-build path spaces and shared external naming functions for same-namespace merges. Keep logical selectors and default paths.
- Collect distinct equipment material bindings per geometry batch before writing. Emit a geometry-only parent only for multiple distinct bindings, preserve single-use models and compare inherited models against original flat pack fingerprints.
- Skin test measured 992,055 bytes flat, 1,259,271 bytes with separate parents, and 963,956 bytes reusing opaque models as parents. Use opaque as parent for translucent pixels and leave binary overlays flat.
- Use explicit RotationMode.LEGACY by default for every client, with opt-in FREE. Keep the existing BetterModel cover solver. Apply group rotations in canonical DisplayContext order, default FIXED, compensating left-hand Y/Z. Validate explicit target against the asset ID and infer trim layout from...
- The 26.3/26.4 gallery explicitly requests FREE to keep its native XYZ comparison. Client version no longer selects an emission mode.
- CubeRotationGroups from BetterModel v3 97db4856 applies to LEGACY on any client. Preserve double precision, bounds checks, bounded search and author order.
- Use BetterModel 3.8.0 public ModelAssetsEvent (PLAYER) and reload events for /pmtest. Keep the manual gallery independent. Bind 12 skin, 48 slot and two wing tags to cached items by RenderSource identity, refreshed with TrackerUpdateAction.itemMapping().
- Use one Vanniktech 0.37.0 Java publication in library for verification, Maven Central and GitHub Packages. Keep Gson API, JOML runtime and annotations compile-only. Isolate release targets in separate jobs and enable signing for Central only. [library/build.gradle.kts]

## Notes
- Free rotation final checks: 19 tests with client jars, Java 21 consumer and Javadoc passed. MCTest 26.4 rendered both 1.21.4 FIXED and 26.4 XYZ twice, 23 scenes, 43 PNGs, SHA-1 229fa80a5c1b076e15585652853f2750e10e58e9. Head coverage identical, face shading differs. See verification/REPORT.md.
- Java presets verified: 20 tests, Javadoc, regular and relocated consumers. All three official pack hashes preserved even with only consumer-all.jar on Java 21. No embedded preset JSON. MCTest 26.4 had identical SHA-1 229fa80a5c1b076e15585652853f2750e10e58e9 across 23 scenes. See...
- Unified armor compiler verification: 23 tests passed including all three official pack fingerprints, Javadoc and both Java 21 consumers. MCTest 26.4 captured 27 scenes / 48 PNGs with one pack load (88af2b9d1cdcb6a518a9ff6f5d52e1281e4370c0). Fallback matched second:knight exactly below the sky....
- Final RPG verification: 24 tests, Javadoc and both Java 21 consumers passed. MCTest 26.4 took 196 PNGs across 62 scenes with one pack load, SHA-1 872f017ed0488c6fa5341d9552e6d099572bc1fd. Each of 12 animated scenes moved all 12 bones with zero paired layer delta. See verification/REPORT.md and...
- New feature: Add test model [test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/GalleryPlugin.java]
- New feature: Add DisplayContext API [library/src/main/java/io/github/toxicity188/playermodel/PlayerModel.java]
- BetterModel 3.8.0 /pmtest passed 34 Gradle tests and MCTest 26.4 integration with 62 stable display UUIDs, zero after removal, external nested equipment, failed reload recovery and restored SHA-1 563908821f9ef0322dd09ec017b79e18e96278d2. See verification/REPORT.md and...
- gotcha: BetterModel 3.8.0 Commands.kt:278 /bm play calls limb.getOrCreate(player.wrap()) on a player EntityTracker. PlayerTag.java:115 only resolves cached Preview DummyTracker sources. pm_player has no cubes and unbound tags return air. Successful pack delivery cannot bind a player.
- New feature: Add test command [test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/GalleryPlugin.java]
- PlayerModel 1.0.0 publication verified with 34 tests, 53 header-only edits, POM and Gradle metadata Java 21 consumers (regular and Shadow), local GPG verification of 5 signatures, stable tag checks and two remote task dry runs. Use :library:publishAllPublicationsToVerificationRepository. No...

## Key files
- `1.21.4`
- `26.3`
- `3.8.0`
- `26.4`
- `104.0`
- `library/build.gradle.kts`
- `rootProject.files`
- `trim_base.png`
- `3.9.0`
- `net.minecraft.commands.synchronization.ArgumentTypeInfos`
- `initial.png`
- `5.13.0`
- `BetterModel/build.zip`
- `PlayerModelTest.onEnable`
- `elytra.png`
- `secondfront.png`
- `secondfoldback.png`
- `ref1.png`
- `head2.png`
- `spread2.png`

## Open questions
- None logged yet.
