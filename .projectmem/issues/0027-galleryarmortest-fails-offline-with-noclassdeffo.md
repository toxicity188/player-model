# #0027 GalleryArmorTest fails offline with NoClassDefFoundError: org/joml/Vector3dc because Paper supplies the plugin's excluded JOML dependency only at server runtime.

- 2026-12-14T15:42:49Z `issue`: GalleryArmorTest fails offline with NoClassDefFoundError: org/joml/Vector3dc because Paper supplies the plugin's excluded JOML dependency only at server runtime.
- 2026-12-14T15:43:31Z `attempt`: Use testRuntimeOnly(libs.joml) for the plugin test without changing the shadow JAR. The 24-test build passed. (worked)
- 2026-12-14T15:43:37Z `fix`: GalleryArmorTest.eachSlotBindsItsOwnSteveJoints passed with JOML on the test runtime classpath only.
