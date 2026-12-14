import xyz.jpenilla.resourcefactory.paper.PaperPluginYaml

plugins {
    java
    alias(libs.plugins.shadow)
    alias(libs.plugins.run.paper)
    alias(libs.plugins.resource.factory)
}

java.toolchain.languageVersion = JavaLanguageVersion.of(25)

tasks.processResources {
    from(rootProject.file("verification/mctest/rotations.bbmodel"))
}

repositories {
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    implementation(project(":library")) {
        exclude(group = "org.joml")
    }
    compileOnly(libs.paper)
    compileOnly(libs.bettermodel)
    testImplementation(platform(libs.junit))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly(libs.joml)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}

tasks.shadowJar {
    archiveClassifier = ""
    relocate("com.google.gson", "io.github.toxicity188.playermodel.internal.gson")
    exclude("module-info.class", "META-INF/versions/*/module-info.class")
}

tasks.jar {
    archiveClassifier = "plain"
}

tasks.assemble {
    dependsOn(tasks.shadowJar)
}

paperPluginYaml {
    name = "PlayerModelTest"
    main = "io.github.toxicity188.playermodel.demo.GalleryPlugin"
    apiVersion = "26.3"
    dependencies {
        server("BetterModel", PaperPluginYaml.Load.BEFORE, required = false)
    }
}

tasks.runServer {
    minecraftVersion("26.3")
    build(277)
    downloadPlugins {
        github("toxicity188", "BetterModel", "3.8.0", "bettermodel-3.8.0-paper.jar")
        github("ViaVersion", "ViaVersion", "5.13.0", "ViaVersion-5.13.0.jar")
    }
    args("--host", "127.0.0.1", "--port", "25584", "--world", "gallery263")
    jvmArgs("-Xmx2G")
}
