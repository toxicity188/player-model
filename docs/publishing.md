# Local verification and releases

## Build from source

Use JDK 25 to run the included Gradle 9.9.4 wrapper. Install JDK 21 for the library and its tests. The two root subprojects are `library` and `test-plugin`. Install Node.js to run the independent consumer checks. No signing key or registry credentials are needed.

```sh
bash gradlew clean checkLicenses test check build :library:javadoc :test-plugin:build
bash gradlew :library:publishAllPublicationsToVerificationRepository
node verification/consumer/verify.mjs
```

On Windows use `./gradlew.bat` instead of `bash gradlew`. The verification repository is under `library/build/repository`. For a separate Gradle project, substitute the absolute path and the version in [gradle.properties](../gradle.properties).

```kotlin
repositories {
    maven { url = uri("/path/to/player-model/library/build/repository") }
    mavenCentral()
}
dependencies {
    implementation("io.github.toxicity188:playermodel:2.0.0-SNAPSHOT")
}
```

The [consumer check](../verification/consumer/verify.mjs) resolves PlayerModel exclusively from that directory. It tests Gradle Module Metadata and Maven POM independently, disabling metadata redirection in POM mode. Both runs compile and execute a Java 21 application and a Shadow JAR with PlayerModel and Gson relocated.

Add `--download` to the verification command to exercise actual Mojang acquisition. CI runs without game assets. For optional client tests, put official jars named `1.21.4.jar`, `26.3.jar` and `26.4.jar` in one directory and run `./gradlew :library:test -PclientDir=/path/to/clients`.

## License headers

Run `bash gradlew applyLicenses` for project-owned Java sources and review the diff. Run `bash gradlew checkLicenses` to verify [LICENSE_HEADER](../LICENSE_HEADER). Keep third-party code and assets outside the header task and preserve attribution in [NOTICE](../NOTICE). All three published JARs carry the license and notices under `META-INF`.

## Publish a stable release

1. Verify the `io.github.toxicity188` namespace on the Central Portal. Make the signing public key available to Central. Configure these Actions secrets at repository level or in the `release` environment.

   | Secret | Value |
   | --- | --- |
   | `MAVEN_CENTRAL_USERNAME` | Central Portal token username |
   | `MAVEN_CENTRAL_PASSWORD` | Central Portal token password |
   | `SIGNING_KEY` | ASCII-armored PGP private key, including the delimiter lines and line breaks |
   | `SIGNING_PASSWORD` | Passphrase for that key |

2. Set `project_version` in `gradle.properties`, update the examples and pass the checks above. Publish a GitHub Release on the tested commit. Use the exact stable version as its tag, for example `1.0.0` without a `v` prefix. Drafts, prereleases and tag pushes alone do not publish packages.
3. Monitor [Publish release](../.github/workflows/release.yml). After the tag check and [build](../.github/workflows/build.yml), two independent jobs publish the same library coordinates. Central signs the binary, sources, Javadoc, POM and module metadata in memory. GitHub Packages uses the automatic `GITHUB_TOKEN` with `packages: write`. No separate publishing token is required.
4. If one job fails, check its registry for an accepted or pending deployment before retrying. Use **Re-run failed jobs** to avoid repeating the successful upload. Never overwrite a released version.
