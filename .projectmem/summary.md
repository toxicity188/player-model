# projectmem - player-model

_Last updated: 2026-12-14_

## Project purpose
Compile player skins, armor and static Blockbench equipment into modern Minecraft resource-pack entries and immutable per-limb item data. Java 21, MIT. The library has no server or rendering-engine dependency.

## Recent issues
- [DONE] #0015 Formatting verification/template.mjs added a space to the PNG data URL prefix. Regenerated template differs from stored fixture. (fixed)
- [DONE] #0014 Resolver eagerly binds geometry of excluded Blockbench cubes. Historical skip traversed references without requiring face data. (fixed)
- [DONE] #0013 Javadoc PlayerLimb link failed after import cleanup and internal Blockbench records lack component descriptions. (fixed)
- [DONE] #0012 Gson record binding accepts explicit null as an absent vanilla layer, dyeable or color field. malformedLayersRetainSourceContext fails. (fixed)
- [DONE] #0011 IDEA baseline flags nullable equipment and test lookups, duplicate template path, skin condition and tracker lifecycle. (fixed)
- [DONE] #0010 IDEA reports Java files outside content roots during baseline inspection. Verify linked Gradle modules and inspection project path. (fixed)
- [DONE] #0009 PowerShell splits -PclientDir=.gradle/research at the dot. Gradle received empty clientDir. Quote property as a single argument. (fixed)
- [DONE] #0008 Blockbench register accepted malformed UUIDs, and extreme UV resolution values could escape as infinite scaled UVs. Enforce canonical UUIDs and bounded finite UV output. (fixed)
- [DONE] #0007 MCTest captured fading loading overlay after successful pack load in gallery-front. Wait for overlay dismissal before first capture. (fixed)
- [DONE] #0006 26.4 elytra.png has fully transparent north UV rectangle and a partial south silhouette. Single-sided item faces make spread wings vanish from the front. Native skull faces backwards in HEAD transform. (fixed)
- ...and 5 older fixed issues not shown (`pjm search`, or `get_issue(issue_id)` via MCP)

## Decisions
- User approved Paper 26.3 build 277 with BetterModel 3.8.0 and ViaVersion 5.13.0 for the Fabric 26.4 client. Use pack format 104.0 for 26.4 and separate gallery263 world. Retain baseline and offline profiles.
- Reuse BetterModel fixed display rotation factorization on baseline 1.21.4 for non-element angles. Keep native ZYX cuboid rotations on 26.3 and 26.4. Do not silently snap or drop arbitrary rotations.
- Keep PlayerModel at the root. Move public values into model, pack, equipment, skin and vanilla. Mark cross-package compiler types internal and hide them from Javadoc. Bind inputs only and retain pack emission.

## Notes
- gotcha: 26.4 trim masks are grayscale. ImageIO getRGB changes raw 192 to 225. Match raw grayscale samples to trim_base.png, not converted brightness, to preserve all eight shades.
- Final local verification: clean build with three client jars passed 9 tests. Java 21 standalone consumer and 26.4 download succeeded. MCTest 26.4 on Paper 26.3-277 via ViaVersion 5.13.0 ran 19 scenes, one pack load and 33 PNGs. See verification/REPORT.md.
- Package refactor verified with 11 tests, 4 baseline pack hashes, clean Javadoc, standalone consumer download, IDEA 30 to 10 external warnings, and MCTest 19 scenes with SHA-1 bf5850bd662b3f6b13c65c02fbf22484ed3f5b93. See verification/REPORT.md.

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
