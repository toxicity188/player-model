plugins {
    base
}

allprojects {
    group = "io.github.toxicity188"
    version = property("project_version").toString()

    repositories {
        mavenCentral()
    }
}
