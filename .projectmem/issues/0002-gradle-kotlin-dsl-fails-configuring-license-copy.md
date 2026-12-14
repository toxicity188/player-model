# #0002 Gradle Kotlin DSL fails configuring license copy with multiple source arguments in library/build.gradle.kts.

- 2026-12-14T12:42:41Z `issue`: Gradle Kotlin DSL fails configuring license copy with multiple source arguments in library/build.gradle.kts.
- 2026-12-14T12:43:10Z `attempt`: Use rootProject.files as the single CopySpec input. Gradle configured both projects. (worked)
- 2026-12-14T12:43:12Z `fix`: Gradle :test-plugin:dependencies --configuration compileClasspath passed after CopySpec change.
