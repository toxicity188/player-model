import assert from "node:assert/strict";
import { mkdirSync, copyFileSync, readFileSync, writeFileSync } from "node:fs";
import { resolve } from "node:path";
import { execFileSync } from "node:child_process";

const version = readFileSync("gradle.properties", "utf8").match(/^project_version=(.+)$/m)[1];
const directory = `library/build/repository/io/github/toxicity188/playermodel/${version}`;
const published = version.endsWith("-SNAPSHOT")
    ? readFileSync(directory + "/maven-metadata.xml", "utf8").match(/<value>([^<]+)<\/value>/)[1]
    : version;
const artifact = `${directory}/playermodel-${published}`;
const root = "io/github/toxicity188/playermodel/";
const metadata = JSON.parse(readFileSync(artifact + ".module", "utf8"));
assert.deepEqual(metadata.variants.map(variant => variant.name).sort(),
    ["apiElements", "javadocElements", "runtimeElements", "sourcesElements"]);

function entriesOf(jar) {
    return execFileSync("jar", ["tf", jar], { encoding: "utf8" }).trim().split(/\r?\n/);
}

for (const [classifier, extension] of [["", "class"], ["-sources", "java"], ["-javadoc", "html"]]) {
    const jar = `${artifact}${classifier}.jar`;
    const entries = entriesOf(jar);
    for (const name of ["META-INF/LICENSE", "META-INF/NOTICE", `${root}PlayerModel.${extension}`]) {
        assert(entries.includes(name), `${jar} is missing ${name}`);
    }
    for (const name of entries) {
        if (name.endsWith("/") || ["META-INF/LICENSE", "META-INF/NOTICE", "META-INF/MANIFEST.MF"].includes(name)) continue;
        if (extension === "html") {
            assert(!/^(assets\/)|\.(class|java|bbmodel|jar)$/.test(name), `Unexpected Javadoc entry: ${name}`);
            continue;
        }
        assert(name.startsWith(root) && !name.startsWith(root + "demo/") && name.endsWith("." + extension),
            `Unexpected entry in ${jar}: ${name}`);
    }
}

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
    exclusiveContent {
        forRepository {
            maven {
                url = uri("../../library/build/repository")
                metadataSources {
                    if (providers.gradleProperty("pomOnly").isPresent) {
                        mavenPom()
                        ignoreGradleMetadataRedirection()
                    } else {
                        gradleMetadata()
                    }
                }
            }
        }
        filter { includeModule("io.github.toxicity188", "playermodel") }
    }
    mavenCentral()
}
dependencies {
    implementation("io.github.toxicity188:playermodel:${version}")
}
application.mainClass = "Consumer"
tasks.shadowJar {
    filesMatching("META-INF/joml.kotlin_module") {
        duplicatesStrategy = DuplicatesStrategy.INCLUDE
    }
    relocate("io.github.toxicity188.playermodel", "consumer.shaded.playermodel")
    relocate("com.google.gson", "consumer.shaded.gson")
}
tasks.runShadow {
    args(file("../../examples").absolutePath)
}
tasks.run {
    val compile = configurations.compileClasspath.get()
    val runtime = configurations.runtimeClasspath.get()
    doFirst {
        check(compile.none { it.name.startsWith("joml-") })
        check(runtime.any { it.name.startsWith("joml-") })
        check((compile + runtime).none { it.name.startsWith("annotations-") })
    }
    args(file("../../examples").absolutePath)
    if (providers.gradleProperty("download").isPresent) args(file("cache").absolutePath)
}
`);
const windows = process.platform === "win32";
const args = ["-p", "build/consumer", "run", "runShadow", "--console=plain"];
for (const pomOnly of [false, true]) {
    console.log(pomOnly ? "Maven POM" : "Gradle Module Metadata");
    const options = pomOnly ? ["-PpomOnly", "--rerun-tasks"] : [];
    if (!pomOnly && process.argv.includes("--download")) options.push("-Pdownload");
    execFileSync(
        windows ? "cmd.exe" : "bash",
        windows ? ["/d", "/c", "gradlew.bat", ...args, ...options] : ["gradlew", ...args, ...options],
        { stdio: "inherit" }
    );
    const shaded = entriesOf(dir + "/build/libs/consumer-all.jar");
    assert(shaded.includes("consumer/shaded/playermodel/PlayerModel.class"));
    assert(shaded.includes("consumer/shaded/gson/Gson.class"));
    assert(!shaded.some(name => name.startsWith(root) || name.startsWith("com/google/gson/")));
}
