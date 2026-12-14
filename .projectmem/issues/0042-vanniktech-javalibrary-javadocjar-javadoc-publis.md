# #0042 Vanniktech JavaLibrary(JavadocJar.Javadoc()) publishes the Javadoc JAR but the generated .module lacks javadocElements, losing the previous Gradle documentation variant.

- 2026-12-14T21:56:52Z `issue`: Vanniktech JavaLibrary(JavadocJar.Javadoc()) publishes the Javadoc JAR but the generated .module lacks javadocElements, losing the previous Gradle documentation variant. [library/build.gradle.kts]
- 2026-12-14T21:57:37Z `attempt`: Use java.withJavadocJar() and JavaLibrary(javadocJar = JavadocJar.None()) to publish the Java component's documentation variant. (worked)
- 2026-12-14T21:57:39Z `fix`: Clean local verification publication generated apiElements, runtimeElements, sourcesElements and javadocElements in playermodel-1.0.0.module.
