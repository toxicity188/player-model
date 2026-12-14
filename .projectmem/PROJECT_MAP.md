# Project Map - player-model

Start with AGENTS.md, README.md and verification/REPORT.md.

- library is a Java 21 compiler. PlayerModel builds Skins and Equipment. Vanilla and Blockbench feed Equipment.Compiler. Pack emits namespaced byte snapshots and item definitions.
- test-plugin uses Paper 26.3, ViaVersion and BetterModel for comparison with the 26.4 Fabric client.
- verification/mctest is independent test infrastructure. verification/consumer generates a temporary Java consumer. verification/template.mjs regenerates examples.
- Gradle Kotlin DSL and gradle/libs.versions.toml pin dependencies. See the README for offline and client fixture checks.
