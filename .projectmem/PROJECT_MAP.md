# Project Map - player-model

Start with AGENTS.md, README.md and verification/REPORT.md.

- library is a Java 21 compiler. VanillaEquipmentCompiler and BlockbenchCompiler register definitions with EquipmentRegistry.EquipmentCompiler. EquipmentRegistry stores runtime lookups. SkinCompiler shares CustomModelDataLayout with the registry. PackBuilder emits namespaced byte snapshots and item definitions.
- Public types live in model, pack, skin, equipment and vanilla. BlockbenchData resolves group references before BlockbenchCompiler converts geometry. AssetReader enforces size and nesting limits.
- test-plugin uses Paper 26.3, ViaVersion and BetterModel for comparison with the 26.4 Fabric client.
- verification/mctest is independent test infrastructure. verification/consumer generates a temporary Java consumer. verification/template.mjs regenerates examples.
- Gradle Kotlin DSL and gradle/libs.versions.toml pin dependencies. See the README for offline and client fixture checks.

## Project purpose
Compile player skins, armor and static Blockbench equipment into modern Minecraft resource-pack entries and immutable per-limb item data. Java 21, MIT. The library has no server or rendering-engine dependency.
