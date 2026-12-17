plugins {
    id("net.fabricmc.fabric-loom") version "1.19-SNAPSHOT"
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

val clientVersion = providers.environmentVariable("PLAYERMODEL_CLIENT").getOrElse("26.4")
val (fabricApi, mcTest) = when (clientVersion) {
    "26.3" -> "0.169.0+26.3" to "26.3.0.4"
    "26.4" -> "0.169.3+26.4" to "26.4.0.1"
    else -> error("Unsupported gallery client $clientVersion")
}

dependencies {
    minecraft("com.mojang:minecraft:$clientVersion")
    implementation("net.fabricmc:fabric-loader:0.20.1")
    implementation("net.fabricmc.fabric-api:fabric-api:$fabricApi")
    runtimeOnly("com.coolerpromc.mctest:mctest-fabric-$clientVersion:$mcTest") {
        isTransitive = false
    }
}

java.toolchain.languageVersion.set(JavaLanguageVersion.of(25))
loom.runs.named("client") {
    jvmArguments.add("-Dmctest.port=25612")
    programArguments.addAll("--width", "1280", "--height", "720", "--username", "ModelTester")
}
