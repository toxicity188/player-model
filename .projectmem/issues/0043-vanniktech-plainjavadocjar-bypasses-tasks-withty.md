# #0043 Vanniktech plainJavadocJar bypasses tasks.withType<Jar>(). META-INF/LICENSE and NOTICE are missing from the local Javadoc JAR.

- 2026-12-14T21:57:09Z `issue`: Vanniktech plainJavadocJar bypasses tasks.withType<Jar>(). META-INF/LICENSE and NOTICE are missing from the local Javadoc JAR. [library/build.gradle.kts]
- 2026-12-14T21:57:41Z `attempt`: Let Java's withJavadocJar() create the JAR so the existing META-INF copy rule runs. (worked)
- 2026-12-14T21:57:43Z `fix`: jar tf found META-INF/LICENSE and META-INF/NOTICE on all three published JARs. Added consumer assertions.
