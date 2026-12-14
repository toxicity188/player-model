# #0044 Verify migration of all 13 BetterModel tags, including missing cape and overlapping equipment by slot.

- 2026-12-14T22:05:01Z `issue`: Verify migration of all 13 BetterModel tags, including missing cape and overlapping equipment by slot. [test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/integration/PlayerTag.java]
- 2026-12-14T22:08:47Z `attempt`: Cape UV and RGB tests passed. Three full-pack fingerprints changed with the two added resources. Check original content separately. (partial)
- 2026-12-14T22:11:34Z `attempt`: All 33 library tests passed with clientDir=.gradle/research. Legacy golden reconstruction omits only the cape item and its linked geometry. (worked)
- 2026-12-14T22:27:53Z `fix`: 35 Gradle tests with 3 official clients and all four Java 21 consumer runs passed. MCTest 26.4 matched original cape and skin in three views, verified 68 UUIDs, four glint slots, reload SHA-1 f2829bbbbadc2d90a2eda9fa7db74d0a71cc9df9, 13 motion scenes with zero drift. See docs/bettermodel-migration.md.
