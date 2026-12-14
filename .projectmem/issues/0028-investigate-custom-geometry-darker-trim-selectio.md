# #0028 Investigate custom geometry darker trim selection, duplicate geometry emission, texture cache misses and CMD allocation against DynamicUV and ArmorModel.

- 2026-12-14T15:55:03Z `issue`: Investigate custom geometry darker trim selection, duplicate geometry emission, texture cache misses and CMD allocation against DynamicUV and ArmorModel.
- 2026-12-14T16:00:08Z `attempt`: Skin single-write test, selected darker palette and all three official client hashes pass. Example pack fingerprint changed after pruning unused bindings. Compare referenced faces and item trees before accepting. (partial)
- 2026-12-14T16:01:36Z `attempt`: Compared full item trees with names replaced by geometry and face-texture hashes. Both normalized to 659012fa41d7d726d12f03e6d1a2a37c2ba8274ac73ad4cce1440cf43c9b200e. Updated example fingerprint. Client-backed :library:test passed. (worked)
- 2026-12-14T16:08:10Z `fix`: 25 tests, 3 official pack hashes, Java 21 consumers and MCTest 26.4 passed. Mixed model writes 5524 to 3028. Selected gold variant darkened all 10705 changed pixels in paired Aegis shots. See verification/REPORT.md.
