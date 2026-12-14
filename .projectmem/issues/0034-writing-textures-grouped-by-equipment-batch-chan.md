# #0034 Writing textures grouped by equipment batch changed 97 obfuscated PNG assignments in the merged pack. Preserve first registration order to keep the atlas stable.

- 2026-12-14T17:02:39Z `issue`: Writing textures grouped by equipment batch changed 97 obfuscated PNG assignments in the merged pack. Preserve first registration order to keep the atlas stable. [library/src/main/java/io/github/toxicity188/playermodel/equipment/Equipment.java]
- 2026-12-14T17:05:33Z `attempt`: Allocate PNG names when registering materials, then emit parents and child models. The 26.3 gallery reproduces every original 26.4 PlayerModel PNG path and CRC. (worked)
- 2026-12-14T17:07:41Z `fix`: 26.3 MCTest control and parent gallery ZIP comparison found zero PNG path/CRC changes. Nine scenes matched exactly below the sky. Only the glint chest area changed.
