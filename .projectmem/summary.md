# projectmem - player-model

_Last updated: 2026-12-14_

## Project purpose
Replace this placeholder with a concise description of what this project does, who it serves, and the main technologies or runtime assumptions.

## Recent issues
- [DONE] #0009 PowerShell splits -PclientDir=.gradle/research at the dot. Gradle received empty clientDir. Quote property as a single argument. (fixed)
- [DONE] #0008 Blockbench register accepted malformed UUIDs, and extreme UV resolution values could escape as infinite scaled UVs. Enforce canonical UUIDs and bounded finite UV output. (fixed)
- [DONE] #0007 MCTest captured fading loading overlay after successful pack load in gallery-front. Wait for overlay dismissal before first capture. (fixed)
- [DONE] #0006 26.4 elytra.png has fully transparent north UV rectangle and a partial south silhouette. Single-sided item faces make spread wings vanish from the front. Native skull faces backwards in HEAD transform. (fixed)
- [DONE] #0005 BetterModel builds its pack after PlayerModelTest.onEnable. Merge at first pack request and inspect current BetterModel overlays. (fixed)
- [DONE] #0004 MCTest initial.png shows the back at the front camera. Inspect FIXED handedness, native head and wings before correcting gallery transforms. (fixed)
- [DONE] #0003 Paper 26.4 starts with whitelist enabled. MCTest ModelTester was denied loopback join. (fixed)
- [DONE] #0002 Gradle Kotlin DSL fails configuring license copy with multiple source arguments in library/build.gradle.kts. (fixed)
- [DONE] #0001 User changed primary target to Minecraft 26.4. Verify Paper build and BetterModel 3.8.0 compatibility, retaining baseline 1.21.4. (fixed)

## Decisions
- User approved Paper 26.3 build 277 with BetterModel 3.8.0 and ViaVersion 5.13.0 for the Fabric 26.4 client. Use pack format 104.0 for 26.4 and separate gallery263 world. Retain baseline and offline profiles.
- Reuse BetterModel fixed display rotation factorization on baseline 1.21.4 for non-element angles. Keep native ZYX cuboid rotations on 26.3 and 26.4. Do not silently snap or drop arbitrary rotations.

## Notes
- gotcha: 26.4 trim masks are grayscale. ImageIO getRGB changes raw 192 to 225. Match raw grayscale samples to trim_base.png, not converted brightness, to preserve all eight shades.
- Final local verification: clean build with three client jars passed 9 tests. Java 21 standalone consumer and 26.4 download succeeded. MCTest 26.4 on Paper 26.3-277 via ViaVersion 5.13.0 ran 19 scenes, one pack load and 33 PNGs. See verification/REPORT.md.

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
