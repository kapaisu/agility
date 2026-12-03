# Agility release candidate

Agility 0.1.0 has a separate client release target for every released Minecraft Java 1.21.x and 26.x patch, using Java 21 and Java 25 respectively
It is a candidate for an initial public release. It is not a claim that every
launcher, operating system or gameplay path has been validated.

See [release targets and GitHub publication](releases.md) for version-specific builds

## Build the distribution

With Java 21, Python 3.11+ and an installed Gradle 9.8.0 distribution:

```sh
python3 tools/release.py --java-home /usr/lib/jvm/java-21-openjdk
```

Use your own JDK path. Add `--gradle-home /path/to/gradle-9.8.0` if Gradle is not
in the local wrapper cache. The release builder compiles the project, runs the
Java and Python suites, checks the API baseline, runs the packaged-agent smoke
test and verifies transformed classes against the pinned official Minecraft
client with `-Xverify:all`. It then compiles the Gradle plugin and packages the
release. It does not open a game window or use Microsoft account credentials.

The normal output directory is `build/releases/0.1.0`. Existing release
directories are not overwritten. Use `--output` to select another location.

`--skip-build` requires an unchanged verification record from
`python3 tools/build.py --verify-minecraft` and already-built plugin artifacts.
A normal build without real-client verification cannot pass this gate.

## Artifacts

- `agility-0.1.0-runtime.zip`: the standalone loader, Python installer and notices.
  This package installs no example or HUD mods and requires no checkout.
- `agility-0.1.0-sdk.zip`: API sources, local development tooling, the Gradle
  plugin, documentation and the standalone mod project. The SDK prepares its
  own verified named-game workspace on first use. Loader and Minecraft bridge
  implementation sources are excluded. Development tooling and API sources
  remain covered by the proprietary license.
- `agility-0.1.0-maven.zip`: a static Maven repository containing the API,
  API sources, Javadocs, loader, plugin implementation and plugin marker POM.
- Separate API, API sources, API Javadocs, loader and plugin JARs.
- `release.json`: supported versions, license, verification provenance,
  SHA-256 artifact hashes and outstanding validation.
- `SHA256SUMS`: checksums for every artifact and the release manifest.

Verify an extracted release directory with:

```sh
python3 tools/release.py --verify build/releases/0.1.0
```

Checksums detect file changes. They are not a publisher identity signature.
No signing key, hosting account or Maven namespace ownership is configured here.

## Install the runtime

Extract the runtime ZIP. Launch the matching vanilla Minecraft version once in the official
launcher, then use Python 3.11 or later:

```sh
python3 install.py --minecraft-dir /path/to/.minecraft --game-dir /path/to/instance
```

The installer reads the version and supported Minecraft releases from the
loader JAR. It validates the agent manifest, copies the loader atomically and
creates a managed version. Account state and launcher profiles are untouched.
Select the printed version in a new launcher installation and set its Game
Directory to the instance directory above. Place native mods under
`agility/mods` inside that instance.

The Python command is cross-platform; launcher directory conventions differ.
Windows and macOS installation still need end-to-end confirmation.

## Develop against the API

The Maven ZIP can be extracted and served by a static Maven repository, or used
as a local file repository. For an API-only mod:

```groovy
repositories {
    maven { url = uri('/absolute/path/to/extracted/maven-repository') }
}
dependencies {
    compileOnly 'dev.agility:agility-api:0.1.0'
}
```

Do not bundle the API in a mod JAR. For named game references, use the included
SDK and its `examples/hello-agility` project. See `gradle-plugin/README.md`.
The root Gradle API module also supports `publish` to `build/maven`. The plugin
build supports its own Maven publication and plugin marker publication.
These outputs have not been uploaded to Maven Central or the Gradle Plugin
Portal, and no public repository URL is claimed.

## License and attribution

Agility uses the Agility Proprietary License 1.0, not an open-source license.
Running official binaries and authoring independent Agility mods are permitted.
Copying the loader into another project, publishing modified builds, forks or
source redistributions requires the applicable rights holder's written
permission. Merely adding credit does not grant that permission.

Permitted redistributions and uses of documentation examples must include:

```text
Inspired by Agility API
```

The license requests the same credit for independent inspiration, without
claiming ownership of ideas or functional behavior. See `LICENSE` for the exact
terms and `THIRD-PARTY-NOTICES.txt` for bundled components.

## Validation before a stable release

Bytecode verification does not establish gameplay stability. Complete these
desktop checks before describing the candidate as stable:

- Run the installed loader from the official Minecraft Launcher with a licensed
  account and the required Java runtime.
- Join and leave worlds, reload resources, open custom screens and exercise HUD,
  keyboard, packet and world-render callbacks. Confirm clean shutdown reports.
- Run a full Gradle mod build, launch and debugger attachment from the extracted
  SDK.
- Repeat installation and gameplay on each operating system being advertised.

No Fabric performance comparison or FPS or power advantage is claimed.
The CI workflow prepares verification artifacts; it does not publish a public
release automatically. Publishing requires repository access and a separate release upload.
