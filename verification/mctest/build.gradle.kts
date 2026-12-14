plugins {
    id("net.fabricmc.fabric-loom") version "1.19.7"
}

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/")
    maven("https://maven.coolerpromc.com/releases/") {
        content {
            includeGroup("com.coolerpromc.mctest")
        }
    }
}

dependencies {
    minecraft("com.mojang:minecraft:26.4")
    implementation("net.fabricmc:fabric-loader:0.20.1")
    implementation("net.fabricmc.fabric-api:fabric-api:0.169.3+26.4")
    runtimeOnly("com.coolerpromc.mctest:mctest-fabric-26.4:26.4.0.1") {
        isTransitive = false
    }
}

java.toolchain.languageVersion.set(JavaLanguageVersion.of(25))
loom.runs.named("client") {
    jvmArguments.add("-Dmctest.port=25612")
    programArguments.addAll("--width", "1280", "--height", "720", "--username", "ModelTester")
}
