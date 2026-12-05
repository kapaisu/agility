# Releases

Agility publishes one loader build for every supported Minecraft version
The API contract is shared and its JAR uses Java 21 bytecode

| Family | Versions | Java |
| :--- | :--- | :--- |
| 1.21.x | 1.21, 1.21.1 to 1.21.11 | 21 or newer |
| 26.x | 26.1, 26.1.1, 26.1.2, 26.2, 26.3 | 25 or newer |

The loader detects the game version at startup and loads the matching verified adapter and bridge
The dedicated server launcher covers the same versions

## Build a release

Install JDK 25 and Python 3.11 or newer
Gradle 9.8 must be available to compile the development plugin

```sh
python3 tools/release.py --java-home /path/to/jdk-25
```

The output directory is `build/releases/0.3.1`
It contains the loader, server launcher, API, sources, Javadocs, runtime installer, SDK, development plugin and Maven repository
`release.json` records the supported Minecraft versions and Java requirements
`SHA256SUMS` covers every download and the release manifest

Check a completed release directory

```sh
python3 tools/release.py --verify build/releases/0.3.1
```

## Publish on GitHub

Push the prepared source commit first, then push a tag for the version

```sh
git tag v0.3.1
git push origin main --tags
```

The Publish release workflow builds and verifies the release, checks the development plugin and example project, then creates a GitHub release with the downloads attached
It uses the workflow's repository token and needs no desktop GitHub credential or additional secret
Existing tags and releases are not overwritten

## Validation level

These are release candidates
Automated checks verify bytecode, bridge linkage, dependency resolution, live dedicated servers and development tools
Official-launcher execution and full Gradle run and debugger behavior still need end-to-end validation
There is no measured FPS or power advantage
