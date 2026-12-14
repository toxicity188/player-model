# #0019 Bundled skin.json and ten armor presets need classpath lookups after relocation. Replace with typed Java presets and verify identical compiled pack, CMD and shaded runtime.

- 2026-12-14T14:26:44Z `issue`: Bundled skin.json and ten armor presets need classpath lookups after relocation. Replace with typed Java presets and verify identical compiled pack, CMD and shaded runtime.
- 2026-12-14T14:31:10Z `attempt`: Replaced skin.json with SkinPreset UV origins, segment offsets and ordered faces. All 20 tests passed with the three official jars, original CMD digest and original synthetic armor pack digest. (partial)
- 2026-12-14T14:33:20Z `attempt`: ArmorPreset builds fresh inside and outside faces from typed points and UVs. Removed 11 JSON presets and Inputs.preset. All 20 tests passed, including offline, CMD and three client pack hashes. (worked)
- 2026-12-14T14:33:57Z `fix`: All 20 library tests passed before and after removing preset loading, including original 1.21.4, 26.3, 26.4 hashes, CMD pixel ordering and repeated offline armor compilation. Relocated consumer check pending.
