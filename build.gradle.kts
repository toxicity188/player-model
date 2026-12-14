plugins {
    base
    alias(libs.plugins.licenser)
}

license {
    rule(file("LICENSE_HEADER"))
    registerTasks("sources", fileTree(rootDir) {
        include("library/src/*/java/**/*.java", "test-plugin/src/*/java/**/*.java")
        include("verification/*.java", "verification/consumer/*.java")
    })
}

allprojects {
    group = "io.github.toxicity188"
    version = property("project_version").toString()

    repositories {
        mavenCentral()
    }
}
