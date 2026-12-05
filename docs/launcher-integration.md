# Launcher integration

Agility runs as a Java startup agent on the vanilla Minecraft client
Dedicated servers use `agility-server-0.3.1.jar` instead; see [dedicated servers](server.md)
A launcher supplies the normal game installation, Java runtime, assets and account session

## Requirements

| Item | Required value |
| :--- | :--- |
| Minecraft | 1.21 to 1.21.11 or 26.1 to 26.3 |
| Java | 21 for 1.21.x, 25 for 26.x |
| Runtime namespace | Official |
| Agility artifact | `agility-loader-0.3.1.jar` |
| Mod directory | `<game directory>/agility/mods` |

One loader JAR serves every supported version and detects the game version at startup
Read its embedded capabilities before choosing a Java runtime

The loader JAR includes the public API, a relocated copy of ASM and a remapped Minecraft bridge for each version
It does not contain Minecraft classes, assets or an account login implementation
A separate API JAR is needed for mod compilation and should not be added to the game classpath alongside the loader

## Construct the launch command

Start from a working vanilla command
For the selected Minecraft version, insert these JVM arguments before the main class or `-jar` argument

```text
-javaagent:/absolute/path/agility-loader-0.3.1.jar
-Dagility.gameDir=/absolute/path/to/instance
-Dagility.minecraft=<exact-version>
```

`agility.minecraft` is optional because the loader reads the version from the game
When it is set and disagrees with the game on the class path, startup stops with a diagnostic

Run Java 21 or newer for 1.21.x and Java 25 or newer for 26.x

Minecraft's `--gameDir` must point to the same instance
Keep the game's existing libraries, native paths, assets, main class and account arguments
Do not combine Agility with another mod loader

Pass arguments as an array when using a process API
A path containing spaces belongs in one argument without extra quote characters embedded in the string

This Python helper adds Agility to a prepared vanilla command

```python
from pathlib import Path
from collections.abc import Sequence


def with_agility(
    vanilla_command: Sequence[str],
    loader_jar: Path,
    game_directory: Path,
    minecraft_version: str,
) -> list[str]:
    if not vanilla_command:
        raise ValueError("A prepared vanilla command is required")
    loader = loader_jar.expanduser().resolve(strict=True)
    if not loader.is_file():
        raise ValueError("The loader must be a JAR file")
    game = game_directory.expanduser().resolve()
    return [
        vanilla_command[0],
        f"-javaagent:{loader}",
        f"-Dagility.gameDir={game}",
        f"-Dagility.minecraft={minecraft_version}",
        *vanilla_command[1:],
    ]
```

Validate the selected version against the loader capabilities before calling the helper

The launcher remains responsible for account authentication and the vanilla `--gameDir` argument
Keep access tokens out of command previews and logs

## Validate before launch

```sh
java -jar agility-loader-0.3.1.jar --version
java -jar agility-loader-0.3.1.jar adapters
java -jar agility-loader-0.3.1.jar capabilities
java -Dagility.minecraft=1.21.11 -jar agility-loader-0.3.1.jar inspect /path/to/instance/agility/mods
```

`inspect` validates mod metadata, dependencies and class visibility without running mod entrypoints
A failed command returns a nonzero exit status and a diagnostic
Actual transformation targets are checked by the agent using the game classpath during startup

Read capabilities from the loader rather than assuming every release supports the same game versions
The embedded `dev/agility/capabilities.json` lists supported Minecraft versions, environments and implemented features

## Install mods

Create `agility/mods` inside the instance and place native mod JARs there
The loader discovers enabled JARs at startup
Files ending in `.jar.disabled` are ignored
Only one version of each mod ID may be installed

Development artifacts with `namespace=named` must be remapped before installation
A mod must not bundle Agility API, loader, bridge, JDK or Minecraft classes
See [mod development](mod-development.md) for descriptors and dependencies

## Official Minecraft Launcher

Launch the selected vanilla Minecraft version once, then run the included installer

```sh
python3 tools/install.py --minecraft-dir /path/to/.minecraft --game-dir /path/to/instance --minecraft-version 1.21.11
```

The installer reads the Minecraft and Java requirements from the loader, copies it to the local library directory and creates an inherited version
The installed profile name includes the selected Minecraft version, for example `agility-1.21.11-0.3.1`
Create a launcher installation using that version and set its game directory to the supplied instance
The installer leaves account files and existing installation profiles untouched
It installs no mods unless `--with-example` is explicitly selected

Other launchers can use the JVM arguments directly
No automatic Prism or third-party profile installation is provided

## Diagnostics

| File | When it is written | Contents |
| :--- | :--- | :--- |
| `agility/compatibility.json` | Startup | Adapter, mods, hooks, selectors and estimated hook costs |
| `agility/profile.json` | Normal JVM shutdown | Callback counts, sampled timings and failures |

Paths are relative to the game directory
A forced process kill can prevent the shutdown report
Console diagnostics use the `[Agility]` prefix
The main-menu version label includes Agility after the bridge is installed

Callback timing is configured with `-Dagility.profileEvery=N`
The default is 64, a value of 1 samples every call and 0 disables timing while preserving counts

## Distribution

The release builder produces a runtime ZIP, loader JAR, API JAR, SDK and Maven repository
See [release packaging](releasing.md) for artifact names and verification
Host artifacts at your chosen destination and verify their expected checksums before use
No public download service or automatic update endpoint is included

Redistributing an unmodified loader requires its license, third-party notices and the credit **Inspired by Agility API** under the [license](../LICENSE)
Minecraft files must come from a legitimate installation or the official download metadata
