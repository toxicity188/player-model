# PlayerModel — Agent Guide and Product Specification

This file is the repository-wide source of truth for implementation and acceptance. Implement the product, not merely a scaffold or a design document. Keep the library independent of BetterModel and of Minecraft server APIs. When an upstream detail differs from an illustrative API or proposed convention below, inspect the actual source and choose the smallest compatible solution; record the decision and update the examples. Do not weaken required behavior to make tests pass.

## 1. Mission and boundaries

PlayerModel (working name; use an existing repository name if already established) unifies player-skin model generation and ArmorModel-style equipment generation, and adds static Blockbench equipment models. BetterModel remains an animation/rendering engine, not a game-content asset compiler. The deliverable is a reusable Java library that compiles input assets into Minecraft resource-pack entries and produces per-limb item-model identifiers and custom model data (CMD) at runtime. Consumers own entity creation, transformations, animation, tracking, packet delivery, scheduling, equipment change detection and resource-pack delivery.

Required: classic/slim player skin, skin overlays, existing segmented player rig, vanilla armor, dye, armor trims, custom 3D equipment from `.bbmodel`, namespaced equipment selection, deterministic pack output, explicit errors, runnable Paper visual test plugin. Include vanilla elytra as a static equipment preset if the existing consumer rig has compatible wing attachment points; otherwise expose a separate left/right wing attachment output and document its transform contract. Glint and original head items/skulls are demonstrated in the test plugin using native item components and transforms, not baked into model JSON. Do not implement arbitrary item or skull model conversion, an animation engine, viewer visibility, MythicMobs placeholders, or server configuration include/exclude rules in the library. Consumers may filter equipment sources before compiling.

## 2. Required upstream research

Read upstream instructions, licenses, actual build files and relevant source at the start. Record resolved commit SHAs and reference paths in README or verification notes. Prefer existing proven algorithms over invention. Reference repositories are read-only; do not modify, push to, or publish from them.

- https://github.com/toxicity188/BetterModel (inspect default branch and supported release): `AGENTS.md`, `api/.../data/raw/ModelData.java`, raw outliner/group/element/texture classes, blueprint/model JSON conversion, `PlayerLimb`, `SkinData`, `PlayerArmor`, `ArmorItem`, `core/.../manager/ArmorManager.kt`, `SkinManagerImpl.kt`, pack and platform item adapters, library loading/relocation and test plugin build. Trace source -> compiler -> pack -> item data -> rendered limb. `ModelData` currently understands Blockbench 5 groups but also references BetterModel configuration; port only static parsing and geometry, not engine dependencies. `ArmorManager` currently downloads latest client and uses explicit texture lists; improve version selection and discovery rather than copying those limitations.
- https://github.com/toxicity188/DynamicUV: `AGENTS.md`, `UVModel`, `UVModelData`, `UVUtil`, `UVElement`, `UVFace`, `UVIndexer`, `UVLoadContext`, test plugin and skin fixture. Locate the actual player preset in the library and BetterModel consumer. Preserve dynamic pixel tint/alpha flag/float semantics and index ordering where applicable.
- https://github.com/toxicity188/ArmorModel: `ArmorModel`, `ArmorResource`, `ArmorDataResult`, `ArmorCustomModelData`, `ArmorImageProcessor`, `ArmorTrimPalette`, `ArmorNameMapper`, JSON templates and test plugin. Preserve visual output, tint and trim palette semantics. Important: the current `ArmorResource` enum has 10 armor resources, not 12; BetterModel `PlayerLimb` has 12 limbs including forearms. Do not invent vanilla armor for absent forearms or assume a one-to-one slot mapping. Derive the baseline from actual consumer and templates.
- https://github.com/toxicity188/viewel: root and verification instructions, test-plugin, `verification/mctest` build and scenario scripts. Reuse the actual MCTest approach, not Viewel's UI architecture.
- https://github.com/jpenilla/run-task and its wiki: use `xyz.jpenilla.run-paper`, `runServer`, documented plugin download support.
- https://github.com/jpenilla/resource-factory: use `xyz.jpenilla.resource-factory-paper-convention` and `paperPluginYaml` (or Bukkit convention if actually required); generate the descriptor during the build.

Inspect official Minecraft item-model/resource-pack and equipment definitions for each tested game version. Verify tool/plugin versions from official sources and pin resolved compatible versions; do not guess current versions or use floating release selectors. Retain upstream license notices and attribution for reused code; verify rights before copying assets. Do not commit downloaded Minecraft jars or extracted proprietary vanilla textures.

## 3. Project layout and engineering rules

Exactly two application Gradle subprojects: `library` and `test-plugin`. Root Gradle Kotlin DSL, wrapper, version catalog and lightweight build conventions (`buildSrc` allowed if useful). MCTest scripts, screenshots and temporary client setup are test infrastructure, not a third application module. Keep them under `test-plugin` or a non-module `verification/` directory. No separate API/core/platform modules, no NMS module, no DI/SPI framework, no generic rendering engine.

- Java 21 library and unit tests; use Java 25 for the Paper test plugin if the selected server requires it. Minecraft modern item model format starts at 1.21.4; support 1.21.4 and newer through tested format profiles, not a blanket claim about untested future versions. Prefer the current stable BetterModel-compatible Paper/client pair for visual tests; also validate the 1.21.4 baseline. Document exact versions and limitations.
- Package root proposal: `io.github.toxicity188.playermodel`; Maven coordinates proposal: `io.github.toxicity188:playermodel`. Follow existing repository conventions if present. MIT for original code subject to upstream notices. No actual publication without authorization.
- Java-only production and test sources; Kotlin DSL for Gradle. JetBrains nullability, English Javadoc on public APIs including record components, `@since`, examples, ownership, exceptions and ordering. Prefer records for immutable values, final classes, package-private internals, `var` when clear, `of(...)`/`builder()` factories. Use `@Contract` only if true. Use Gson, fastutil and JOML only as justified by existing patterns; no server/BetterModel dependency in library, even compileOnly. DynamicUV/ArmorModel algorithms may be ported; avoid permanent dependencies on both legacy libraries, cycles and duplicate implementations.
- Keep public contracts small; inspect call paths before introducing abstractions. No mutable collections, arrays or images escaping immutable compiled results. A read-only view is not an immutable snapshot. Close streams, archives and HTTP bodies; preserve causes and context in unchecked domain errors. Test smallest failing case before fixes. Conventional Commits if committing locally is permitted; never push, release, tag or deploy without authorization.

## 4. Architecture and lifecycle

One normalized static geometry representation (elements, face UVs, texture references, limb-local transforms, material bindings) and one pack emission/identifier allocation pipeline. Presets and bbmodel readers are input producers. Dynamic pixel skin, static textured geometry and tint/palette layers are distinct material strategies where needed; do not force all equipment into per-pixel geometry or force unrelated algorithms into a universal abstraction.

Compilation is explicit and potentially expensive: discover sources -> parse/validate -> normalize geometry -> build per-limb models and item definitions -> allocate CMD indices -> emit resources -> return immutable compiled snapshot. Runtime skin encoding may read image pixels once per skin change; equipment lookup must not parse JSON, decode images, download or write pack files. Repeated equipment lookups should reuse precomputed data where meaningful; no per-tick work required. Keep compiled snapshots thread-safe; caller owns reload, caching of player state and atomic publication. New assets require recompilation and matching client pack. Changing a known skin, equipment asset, dye or trim must not require a new pack.

## 5. Public API contract

Names below specify the target consumer experience, not a mandate to create unnecessary classes. Preserve capabilities and document justified signature adjustments after upstream analysis. Avoid Bukkit/Fabric types throughout.

```java
var model = PlayerModel.builder()
    .namespace("bettermodel")
    .targetVersion("1.21.4")
    .vanillaAssets(assets)
    .equipmentDirectory(equipmentRoot)
    .build();
for (var resource : model.resources()) {
    pack.add(resource.path(), resource.bytes());
}
var skin = model.skin(image, SkinType.SLIM);
var head = skin.part(PlayerLimb.HEAD);
var armor = model.equipment(EquipmentData.builder()
    .slot(EquipmentSlot.CHEST)
    .asset(ResourceKey.of("example", "knight"))
    .color(0xAA3311)
    .build());
var chest = armor.part(PlayerLimb.CHEST);
```

- `PlayerModel.Builder`: namespace, target pack format/version, optional vanilla source, zero or more explicit equipment sources/directories, output naming/obfuscation hooks if needed for BetterModel integration. Accept caller-supplied assets without requiring a network connection; allow building skin-only/custom-only libraries. Builder is mutable and not thread-safe; build snapshots inputs. Support directory and caller-supplied bytes/streams with clearly documented ownership. No global singleton.
- `ResourceKey`: validated namespace/path, canonical `namespace:path` string, equality by logical identity. Separate logical source IDs from generated/obfuscated output IDs. Reject invalid paths, traversal, absolute paths and ambiguous duplicates. `PackResource`: relative pack path and immutable byte content (defensive copies or safe write API). `resources()` returns deterministic immutable snapshot, suitable for adding to a consumer pack; do not require a particular pack zipper or overwrite consumer `pack.mcmeta`.
- `PlayerLimb`: HEAD, CHEST, WAIST, HIP, LEFT_ARM, LEFT_FOREARM, RIGHT_ARM, RIGHT_FOREARM, LEFT_LEG, LEFT_FORELEG, RIGHT_LEG, RIGHT_FORELEG. Use established BetterModel anatomical side, pivot, scale and FIXED display conventions. Enum order is not an implicit wire protocol. Provide a documented attachment transform/pivot contract for all outputs; optional wings are separate attachment points, not silently added to this 12-part rig.
- `SkinType`: CLASSIC, SLIM. Skin input `BufferedImage` or equivalent documented format; normalize supported legacy skin layouts if existing implementation does, otherwise explicitly reject and document. Caller supplies skin type rather than unreliable pixel heuristics. Expose independent overlay toggles matching existing consumer behavior. `skin(...)` returns all applicable limb model data; no skin service or profile fetching.
- `EquipmentSlot`: HEAD, CHEST, LEGS, FEET; elytra uses CHEST and distinct attachment data if necessary. `EquipmentData`: namespaced asset, slot, optional dye RGB, optional trim pattern/material (or explicit palette), with defaults and clear validation. Dye values 0..0xFFFFFF. No enchanted state in CMD unless a proven model-specific need; native glint is external. Resolve trim palette and vanilla dye defaults at correct layer. Unknown asset/slot combination is distinct from a valid asset with no geometry on a particular limb; expose explicit lookup result/diagnostic or documented exception. No silent fallback to unrelated armor. Unspecified/removed equipment is represented explicitly by consumer or empty result.
- `CompiledParts`: immutable limb map with `part(limb)` documented as nullable (absent geometry) or Optional, and immutable `parts()`. Do not allocate dummy items for absent limbs. If overlapping skin and equipment need independent displays, return separate models; if a proven existing composite contract can preserve the behavior, expose it without making consumers manage CMD index arithmetic. Document composition strategy and native glint isolation (armor must not make skin glint).
- `ModelData`: item model key and CMD lists `strings`, `colors`, `floats`, `flags`, using immutable snapshots (primitive lists when justified). Empty arrays mean no entries, not missing required indices. RGB tint is 24-bit, flags Boolean, floats finite. Document fixed index layout/defaults and how to replace all four component lists on item reuse. One common result type for skins and equipment; consumers convert it to native components. Do not expose Gson AST or mutable compiler internals as runtime API.
- `VanillaAssets`: explicit version + `fromJar(Path)` or equivalent and optional `download(version, cacheDirectory)`; no download in skin/equipment lookup. Diagnostics include stage, asset ID, source path, offending element/group and cause as applicable. Invalid explicit source fails compilation by default; optional vanilla failure can be reported and isolated by caller without losing custom/skin functionality. Never swallow errors.

## 6. Player and vanilla presets

Reconstruct exact rig dimensions, origins, display transformations, UVs and overlay semantics from DynamicUV and BetterModel, including mirrored limbs, segmented torso, elbows and knees. Export a reproducible Blockbench authoring template with correctly named groups, reference pose and pivots (reference geometry must be clearly excluded from output). Test asymmetric skin textures, alpha/transparent overlays, classic vs slim arms and no unintended seams. Match old renderer rather than a superficially similar screenshot.

Vanilla armor: reproduce existing ArmorModel geometry, inflate, UV splitting, armor slot/layer assignment, dyeable layers and 8-step trim palette behavior (verify actual index order and shade mapping). Discover equipment definitions from `assets/<ns>/equipment/**/*.json` and resolve humanoid/humanoid_leggings layers and texture references according to the selected game version; support multiple layers and correct dye defaults. Handle differing versions of trim/palette definitions and available materials. Do not assume asset IDs equal material names or that all materials have both textures. Missing optional layers are diagnosed appropriately; valid absent limbs remain absent. Preserve trim shading and alpha masks, base/overlay ordering, and skin/armor alignment. Existing custom texture pairs and palette inputs should have a migration path through source input APIs; document old IDs versus new namespaced IDs.

Elytra: use actual wing textures and vanilla reference geometry, expose left/right static attachment models and fixed pivot/scale contract, validate folded and spread static poses; animation remains consumer-owned. Native head item/skull and glint demos are test plugin concerns; ensure armor/elytra-only glint, not skin or unrelated slots.

## 7. Blockbench equipment format

Discover `assets/<namespace>/equipment/<path>.bbmodel` under explicit source roots. ID is `<namespace>:<path>` without suffix. Allow nested paths. Same asset ID can describe multiple slots; unrelated namespaces never collide. Duplicate asset+slot across sources is an error by default; explicit overrides only if documented. A custom model must not accidentally replace vanilla definitions through generated path collisions.

Authoring convention (new format, not a claim of ModelEngine import compatibility):

```text
knight.bbmodel
  helmet
    ph_head
    ph_dyed_jewel
      gem
  chestplate
    pc_chest
    dyed_pc_cloth
    pw_waist
    pla_left_arm
      plfa_left_forearm
        dyed_cuff
    pra_right_arm
      prfa_right_forearm
        dyed_cuff
  leggings
    phip_hip
    pll_left_leg
    prl_right_leg
  boots
    plfl_left_foreleg
    prfl_right_foreleg
```

Keep the exact slot roots `helmet`, `chestplate`, `leggings` and `boots`. A model may define any subset of slots and limbs. Store the twelve BetterModel bone tags alongside the standard pivots in `PlayerLimb`. Use no BetterModel dependency or dynamic tag registry. Read case-insensitive leading underscore-separated tags up to the first ordinary word, reserving the last word for the name. Keep exact legacy limb names for unbound groups.

Walk groups recursively. Inherit the parent's limb until another tag changes it for that subtree. Preserve all parent transforms before subtracting the selected pivot. Merge geometry by slot and limb, keeping different slots independent. Reject conflicting limb tags in one prefix and visible exported cubes without a limb. The standalone group or prefix `dyed` tints its subtree in either tag order, including nested limb changes. The default dye is white. Other cubes retain their textures. Reject unsupported trim requests. Arbitrary geometry has no inferred vanilla trim UVs.

Support static cube geometry, Blockbench 4.x and 5.x outliner/group encodings, UUID references, nested groups, origin, rotation, inflate, per-face UV and UV rotation, embedded PNG and source-relative textures, multiple textures, texture resolution, visibility/export semantics (verify upstream). Normalize parent transforms into limb-local coordinates with correct handedness, pivot, scale and rotation order. Do not reset group rotation or lose faces. Ensure all referenced UUIDs/textures resolve. Authors split cubes at joints using the template. Do not cut cubes automatically.

Minecraft item model element rotation limits differ by target format. Reuse proven BetterModel decomposition/emission where representable; reject unsupported geometry with meaningful diagnostics, never silently snap/flatten rotations. No mesh, animation, IK, Molang, arbitrary shaders or arbitrary texture URLs. Static geometry may ignore animation tracks only with documented semantics; unsupported geometry is an error. Bound JSON/image/archive input size, nesting and decoded image dimensions; reject cycles, duplicate UUIDs, traversal, symlink escapes and invalid numeric data. Resolve external textures within explicitly authorized source roots only. No arbitrary network fetch from bbmodel.

## 8. Resource pack and vanilla asset extraction

Use modern item definitions (`assets/<ns>/items/...json`) referring to generated model JSON and textures under appropriate paths. Use `minecraft:composite`, `minecraft:select`, `minecraft:custom_model_data` and tint/condition/range mechanisms only as supported by actual target client. Verify per-version schema; don't generate JSON based solely on guessed syntax. Use static models for ordinary armor, tint indices for dye/trim, DynamicUV pixel strategy for skins. Compile selection cases and CMD layouts together, preserving meaningful layer order; no consumer index offsets. Empty fallback renders no unwanted item. Separate equipment ID, slot and limb selection so dye/trim changes are runtime-only. Preserve alpha and original PNG color; generate only necessary derived textures. Deduplicate identical content when safe; do not merge models with distinct tint layouts.

Deterministic path allocation, reference closure and JSON bytes across repeated builds and shuffled source enumeration; sorted traversal only where it does not alter semantic layer order. Detect conflicting pack entries; allow identical duplicates only intentionally. Provide caller namespace and optional deterministic name mapping without breaking references or CMD. Pack output must be composable with BetterModel packs. Document pack metadata/version profile requirements; test plugin generates matching `pack.mcmeta`, library returns entries rather than owning complete pack metadata.

Use Mojang version manifest -> exact version metadata -> client download metadata. Validate HTTP status, size and SHA-1 from official metadata, use timeouts, temp files and atomic cache replacement, verify cached data and close resources. Use per-version cache and handle interrupted/corrupt downloads. Explicit local client jar works offline. Extract only needed equipment JSON/textures/trim palettes; no full archive extraction, zip-slip, or redistributing downloaded jar/assets. Never silently substitute latest release for requested version. Caller may choose whether optional vanilla acquisition fails or proceeds without vanilla. Unit-test download/cache handling with local fixtures or mock HTTP rather than requiring internet in CI.

## 9. Test plugin and actual-client visual verification

`test-plugin` is the only server-dependent module. Use `xyz.jpenilla.run-paper` from run-task; pin Paper and use `runServer` to install the built test plugin and download a pinned compatible BetterModel release through documented plugin download DSL or verified release URL. Use resource-factory Paper convention to generate descriptor, including appropriate BetterModel dependency/load ordering if direct API used. Library dependencies must be available at plugin runtime through correct shading/loading; inspect jar and prevent conflicting classes. Keep production library clean. Do not add NMS even to test plugin unless explicitly approved.

Primary verification is a deterministic static gallery built using Paper `ItemDisplay` directly (manual display transformations), with a BetterModel-backed reference/consumer scene using its real public API and an actual model fixture. Inspect the real BetterModel APIs before wiring. If a released engine does not expose a suitable injection API, use manual displays aligned to its documented rig and keep BetterModel reference model as a comparison; report that this is not full integration. Do not patch upstream or pretend the installed release uses the new library. Provide simple reproducible commands such as `/playermodeltest gallery`, `/playermodeltest pose <name>`, `/playermodeltest clear`; names may follow existing conventions. Clean entities, pack host and resources on shutdown; all world/entity access on correct server thread. Use local isolated world, fixed camera positions, background, lighting, time and render settings. Pack host binds locally and client confirms successful pack load before capture. Do not require real player accounts, public server, production world, or credentials. Do not accept EULA on user behalf.

Gallery and required evidence (static poses, not animation stress tests):

| Scene | Acceptance |
| --- | --- |
| Classic and slim | Asymmetric pixel fixture, correct front/back/side UV, arm width, all 12 pivots |
| Skin overlays | Hat/jacket/sleeves/pants, transparent and opaque pixels, toggle behavior |
| Vanilla armor | All available baseline materials/slots, compare original ArmorModel/vanilla geometry; no invented forearm coverage |
| Dye | Leather/default and contrasting custom RGB, overlay unaffected |
| Trim | Representative contrasting trim patterns/palettes, correct 8 shade mapping and alpha |
| Custom armor | Multi-slot model, multiple textures, nested rotated cube, dyed subgroup, missing limbs, namespaced collision fixture |
| Joints | Rest pose plus fixed 90-degree elbow/knee poses, inspect pivots, clipping and UV seams |
| Elytra | Folded/spread static left/right attachment geometry and native glint |
| Head items/glint | Ordinary head item and skull reference transform; enchanted armor glints without skin glint |
| Selection | A few discrete snapshots after changing asset/dye/trim and clearing slot; same pack hash, no per-frame testing |
| Pack/consumer | All references resolve; matching pack accepted; adapter correctly sets all CMD lists |

Use MCTest following actual official installation and viewel scenario examples. Agent owns setup, launch and execution: discover installed MCP tools or configure compatible client, verify real schema, launch matching local Paper and Fabric/MCTest client, join, load pack, run gallery commands, set camera and capture front/back/side views and fixed bent poses. Pin game/client/plugin versions, resolution, GUI scale, lighting and pack hash. Prefer 512–768 px previews and original PNG for precise seams. Compare against native player/armor reference or existing implementation using same pose/camera; screenshots are evidence, not a substitute for model data assertions. Inspect actual images, fix root cause and rerun same scene. Record screenshot paths, commands and pass/fail by scene in a concise verification report. Retain selected evidence and scripts; ignore run dirs, downloaded binaries, caches, logs, worlds and transient screenshots. If installation, graphics, EULA, permissions or MCP restart blocks testing, document exact blocker and commands to reproduce; continue independent checks and mark visual tests NOT RUN, not passed. No fake screenshots or claims. Do not expand into animation timing, packet throughput, per-viewer tracking, concurrent server lifecycle tests or a separate verification module.

## 10. Automated checks and release readiness

Unit tests are required despite static visual focus: old preset parity fixtures; 4.x/5.x parser; embedded/external texture and UV rotation; transform/pivot math; invalid UUID/group/texture, traversal and malformed input; dye/trim index ordering, alpha, slot isolation, empty/unknown behavior; resource key validation, collisions, deterministic paths/JSON/CMD, complete model/texture references; immutable input/output ownership; versioned vanilla fixture and cache integrity; no recompilation on runtime selection. Verify generated resource schema for each declared target and run actual client at least for selected current pair and minimum baseline where infrastructure permits. Test public examples in a standalone Java consumer via temporary Gradle project or fixture, not a committed third module; confirm no Paper/BetterModel/NMS in published dependencies. Check JAR contents, source/Javadoc artifacts, generated plugin descriptor and pinned dependency metadata.

Run wrapper `clean test check build`, `:library:javadoc`, `:test-plugin:build`, local publication/consumer resolution if configured, and `:test-plugin:runServer` for visual verification. CI must run ordinary build/tests/Javadoc without interactive client, secrets or downloaded proprietary assets. Configure publication metadata and license but never actually publish externally. README: setup, quick start, pack integration, authoring template, source layout, coordinate/slot conventions, supported formats/versions, migration examples from DynamicUV and ArmorModel, limitations and test commands. Document any breaking differences in generated paths, data indices, texture or rendering behavior; new library need not be binary-compatible with old libraries.

### Publication and license maintenance

- Keep a single Vanniktech Java publication in `library` at `io.github.toxicity188:playermodel`. Read the version from `project_version`. Preserve the Java 21 API, runtime and documentation variants. Never publish the test plugin, fixtures, client assets or verification output.
- Run `./gradlew clean checkLicenses test check build :library:javadoc :library:publishAllPublicationsToVerificationRepository` and `node verification/consumer/verify.mjs`. Keep both the POM-only and Gradle metadata consumer checks, including relocation. Ordinary builds must work without signing keys or registry credentials.
- Keep [LICENSE_HEADER](LICENSE_HEADER) on project-owned Java sources in both modules and verification tools. Extend the source patterns when adding new source roots. Use `./gradlew applyLicenses`, review attribution, and run `./gradlew checkLicenses`. Preserve upstream licenses, headers and NOTICE. Include LICENSE and NOTICE in all published JARs.
- Follow [the release guide](docs/publishing.md). Only a published stable GitHub Release with a tag matching `project_version` can trigger remote CI publication. Keep Central signing and GitHub Packages permissions isolated by job. Never publish, tag, push or create a release without explicit user authorization.

## 11. Execution order and definition of done

1. Inspect upstream at pinned revisions, map exact call paths, compare presets, establish baseline fixtures and target versions. Record findings and decisions; then implement, not just plan.
2. Bootstrap two-module build, immutable public data/key/resource contracts, minimal valid static model and deterministic pack writer. Compile a real consumer example.
3. Port DynamicUV player preset and runtime encoder; verify actual geometry and alpha. Port ArmorModel vanilla armor/dye/trim, asset extraction and versioned resolution; establish parity.
4. Implement static bbmodel parser, source discovery, named slots/limbs and dye groups, geometry normalization and authoring template; validate diagnostics and pack references. Add elytra attachment output and migration examples.
5. Build/run test plugin with run-task and resource-factory, install BetterModel reference, execute MCTest static gallery, fix discrepancies and rerun. Finish tests, Javadoc, README, consumer checks and verification report.

Do not stop after a stage just to ask approval for routine internal choices. Do not turn missing upstream capabilities into fake implementation or omit required behavior. Preserve a working build after each stage; if a genuine external blocker prevents one check, complete other independent work. Final report must identify implemented capabilities, actual commands/results, source revisions, visual evidence, unresolved gaps, API/compatibility decisions, and what remains for BetterModel integration. Distinguish implemented, verified, failed and not run. The central success criterion is that BetterModel can consume compiled resources and item data without acquiring new content compiler complexity.
