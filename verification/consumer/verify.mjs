import { mkdirSync, copyFileSync, writeFileSync } from "node:fs";
import { resolve } from "node:path";
import { execFileSync } from "node:child_process";

const dir = resolve("build/consumer");
mkdirSync(dir + "/src/main/java", { recursive: true });
copyFileSync("verification/consumer/Consumer.java", dir + "/src/main/java/Consumer.java");
writeFileSync(dir + "/settings.gradle.kts", `
rootProject.name = "consumer"
dependencyResolutionManagement {
    versionCatalogs {
        create("libs") { from(files("../../gradle/libs.versions.toml")) }
    }
}
`);
writeFileSync(dir + "/build.gradle.kts", `
plugins {
    application
    alias(libs.plugins.shadow)
}
java.toolchain.languageVersion = JavaLanguageVersion.of(21)
repositories {
    maven { url = uri("../../library/build/repository") }
    mavenCentral()
}
dependencies {
    implementation("io.github.toxicity188:playermodel:1.0.0")
}
application.mainClass = "Consumer"
tasks.shadowJar {
    relocate("io.github.toxicity188.playermodel", "consumer.shaded.playermodel")
    relocate("com.google.gson", "consumer.shaded.gson")
}
tasks.runShadow {
    args(file("../../examples").absolutePath)
}
tasks.run {
    args(file("../../examples").absolutePath)
    if (providers.gradleProperty("download").isPresent) args(file("cache").absolutePath)
}
`);
const windows = process.platform === "win32";
const args = ["-p", "build/consumer", "run", "runShadow", "--console=plain"];
if (process.argv.includes("--download")) args.push("-Pdownload");
execFileSync(
    windows ? "cmd.exe" : "bash",
    windows ? ["/d", "/c", "gradlew.bat", ...args] : ["gradlew", ...args],
    { stdio: "inherit" }
);
