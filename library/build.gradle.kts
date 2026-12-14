import com.vanniktech.maven.publish.JavaLibrary
import com.vanniktech.maven.publish.JavadocJar

plugins {
    `java-library`
    alias(libs.plugins.maven.publish)
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(21)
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

val repositoryUrl = "https://github.com/toxicity188/player-model"

mavenPublishing {
    coordinates(group.toString(), "playermodel", version.toString())
    // Use the Java component's Javadoc variant so it carries the same notices as the other JARs.
    configure(JavaLibrary(javadocJar = JavadocJar.None()))
    pom {
        name = "PlayerModel"
        description = "Compile player skins and equipment for modern Minecraft item displays."
        inceptionYear = "2026"
        url = repositoryUrl
        licenses {
            license {
                name = "MIT License"
                url = "https://opensource.org/license/mit"
                distribution = "repo"
            }
        }
        developers {
            developer {
                id = "toxicity188"
                name = "toxicity188"
                url = "https://github.com/toxicity188"
            }
        }
        scm {
            url = repositoryUrl
            connection = "scm:git:$repositoryUrl.git"
            developerConnection = "scm:git:ssh://git@github.com/toxicity188/player-model.git"
        }
    }
}

publishing.repositories.maven {
    name = "verification"
    url = uri(layout.buildDirectory.dir("repository"))
}

when (providers.gradleProperty("releaseTarget").orNull) {
    "central" -> mavenPublishing {
        publishToMavenCentral()
        signAllPublications()
    }
    "github" -> publishing.repositories.maven {
        name = "GitHubPackages"
        url = uri("https://maven.pkg.github.com/toxicity188/player-model")
        credentials {
            username = providers.environmentVariable("GITHUB_ACTOR").orNull
            password = providers.environmentVariable("GITHUB_TOKEN").orNull
        }
    }
}
