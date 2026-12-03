# Releases

Agility publishes a separate loader build for each verified Minecraft version
The API contract is shared and its JAR uses Java 21 bytecode

| Family | Target | Java | Tag |
| :--- | :--- | :--- | :--- |
| 1.21.x | 1.21.11 | 21 | `v0.1.0-mc1.21.11` |
| 26.x | 26.3 | 25 | `v0.1.0-mc26.3` |

These are exact targets and do not imply support for every patch in either family
Additional versions require a pinned game definition, a compatible bridge and successful verification

## Build a target

Install JDK 21 for the public API and base tests
The 26.3 target also requires JDK 25
Gradle 9.8 must be available to compile the development plugin

```sh
python3 tools/release_target.py --minecraft 1.21.11 --java-home /path/to/jdk-21
```

```sh
python3 tools/release_target.py --minecraft 26.3 --java-home /path/to/jdk-25 --base-java-home /path/to/jdk-21
```

The output directories are `build/releases/0.1.0-mc1.21.11` and `build/releases/0.1.0-mc26.3`
Each contains the loader, API, sources, Javadocs, runtime installer, SDK, development plugin and Maven repository
`release.json` records the exact Minecraft and Java requirements
`SHA256SUMS` covers every download and the release manifest

## Publish on GitHub

Push the prepared source commit first
Create and push a tag for each target

```sh
git tag v0.1.0-mc1.21.11
git tag v0.1.0-mc26.3
git push origin main v0.1.0-mc1.21.11 v0.1.0-mc26.3
```

The Publish release workflow builds and verifies each target, checks the development plugin and example project, then creates a GitHub prerelease with the downloads attached
It uses the workflow's repository token and needs no desktop GitHub credential or additional secret
Tags must match the Agility version and an entry in `tools/minecraft_versions.json`
Existing tags and releases are not overwritten

The workflow can also be run from the Actions page by selecting the desired target
Manual dispatch publishes the checked-out commit and creates its version-specific release tag

## Publish verified local artifacts

A machine with GitHub CLI access can publish a completed target build directly

```sh
python3 tools/publish_release.py --tag v0.1.0-mc1.21.11 --dry-run
python3 tools/publish_release.py --tag v0.1.0-mc1.21.11
```

The publisher validates artifact checksums, Minecraft target and Java requirements before running GitHub CLI
The source tree must be committed before publishing
Use the matching 26.3 tag to publish that target

## Validation level

These are release candidates
Automated checks verify bytecode, bridge linkage, dependency resolution and development tools
Interactive gameplay, official-launcher execution and full Gradle run and debugger behavior still need end-to-end validation
There is no measured FPS or power advantage
