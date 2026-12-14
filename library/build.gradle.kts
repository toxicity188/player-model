plugins {
    `java-library`
    `maven-publish`
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(21)
    withSourcesJar()
    withJavadocJar()
}

base.archivesName = "playermodel"

dependencies {
    compileOnly(libs.annotations)
    api(libs.gson)
    implementation(libs.joml)
    testCompileOnly(libs.annotations)
    testImplementation(platform(libs.junit))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    maxHeapSize = "1g"
    val clientDir = providers.gradleProperty("clientDir")
    if (clientDir.isPresent) {
        val directory = rootProject.file(clientDir.get())
        inputs.files(listOf("1.21.4", "26.3", "26.4").map { directory.resolve("$it.jar") })
        systemProperty("clientDir", directory.absolutePath)
    }
}

tasks.withType<Jar>().configureEach {
    from(rootProject.files("LICENSE", "NOTICE")) {
        into("META-INF")
    }
}

publishing {
    publications.create<MavenPublication>("library") {
        from(components["java"])
        artifactId = "playermodel"
        pom {
            name = "PlayerModel"
            description = "Compile player skins and equipment for modern Minecraft item displays."
            url = "https://github.com/toxicity188/player-model"
            licenses {
                license {
                    name = "MIT"
                    url = "https://opensource.org/license/mit"
                }
            }
            developers {
                developer {
                    id = "toxicity188"
                }
            }
            scm {
                url = "https://github.com/toxicity188/player-model"
                connection = "scm:git:https://github.com/toxicity188/player-model.git"
            }
        }
    }
    repositories.maven {
        name = "verification"
        url = uri(layout.buildDirectory.dir("repository"))
    }
}
