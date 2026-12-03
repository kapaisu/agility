<p align="center">
  <img src="docs/assets/agility-cover.svg" alt="Agility Minecraft mod loader and API" width="100%">
</p>

<p align="center">
  <a href="docs/launcher-integration.md">Launcher integration</a>&nbsp;&nbsp;&nbsp;&nbsp;
  <a href="docs/mod-development.md">Make a mod</a>&nbsp;&nbsp;&nbsp;&nbsp;
  <a href="docs/api-site">API reference</a>&nbsp;&nbsp;&nbsp;&nbsp;
  <a href="#build">Build</a>&nbsp;&nbsp;&nbsp;&nbsp;
  <a href="LICENSE">License</a>
</p>

Agility is an independent Minecraft mod loader and API focused on deliberate scheduling, measurable callback cost and control over game hooks

This repository contains the loader, public API, launcher integration tools, development plugin and example mods

**Minecraft Java 1.21.x and 26.x** &nbsp; **Client only** &nbsp; **Release candidate**

## Releases

| Minecraft | Java | Release tag |
| :--- | :--- | :--- |
| 1.21, 1.21.1 to 1.21.11 | 21 or newer | `v0.1.0-mc<exact-version>` |
| 26.1, 26.1.1, 26.1.2, 26.2, 26.3 | 25 or newer | `v0.1.0-mc<exact-version>` |

Each target has its own loader build, runtime installer, SDK and checksums
The public API uses Java 21 bytecode for both targets
Each listed patch has its own verified adapter and loader artifact

[Release downloads](https://github.com/kapaisu/agility/releases) and [release instructions](docs/releases.md)

## Built into the API

| System | Available now |
| :--- | :--- |
| Method hooks | Cancellable injections, argument modifiers and return modifiers |
| Instruction hooks | INVOKE, FIELD, CONSTANT and TAIL with ordinals and BEFORE or AFTER placement |
| Local capture | Explicit JVM slots with type checks and write-back |
| Redirects | Supported method calls and field operations |
| Member access | Typed field accessors and method invokers |
| Events | Tick, frame completion, input, HUD, world presence, packets and rendering entry hooks |
| Scheduling | Interval callbacks and a bounded client-thread handoff queue |
| Profiling | Per-callback counts, sampled timings and failure reports |
| Mod loading | Dependency-aware class isolation and SemVer dependency checks |
| Development | Official-name remapping, Gradle build tasks, separate test instances and debugging |

Tick callbacks run from a deadline queue, with deterministic hook priorities and dependency order

An ordinary callback exception disables that callback individually

## Add Agility to a launcher

Choose the loader build for the exact Minecraft version and add it as a Java startup agent to a vanilla Minecraft command
Keep the existing game libraries, main class, assets and authenticated account arguments

```text
-javaagent:/absolute/path/agility-loader-0.1.0-mc1.21.11.jar
-Dagility.gameDir=/absolute/path/to/instance
-Dagility.minecraft=1.21.11
```

Use the same instance directory for Minecraft's `--gameDir`
Native mods belong in `agility/mods` inside that directory
No example mods are installed automatically

The loader can inspect a mod directory before launch

```sh
java -jar agility-loader-0.1.0-mc1.21.11.jar inspect /path/to/instance/agility/mods
java -jar agility-loader-0.1.0-mc1.21.11.jar capabilities
```

[Launcher integration guide](docs/launcher-integration.md) covers argument handling, installation, version checks, diagnostics and packaging

## Make a mod

Compile against the public API without shading it into your mod
Implement `AgilityMod` and register callbacks during initialization

```java
package example;

import dev.agility.api.AgilityMod;
import dev.agility.api.ModContext;

public final class FrameMonitor implements AgilityMod {
    @Override
    public void onInitialize(ModContext context) {
        context.everyTicks("sample-fps", 20, tick -> {
            int fps = context.client().fps();
            System.out.println("[Frame Monitor] FPS " + fps);
        });
    }
}
```

Add `agility.mod.properties` to the JAR root

```properties
id=frame_monitor
version=1.0.0
api=1
minecraft=1.21.11
environment=client
entrypoint=example.FrameMonitor
```

| Example | What it demonstrates |
| :--- | :--- |
| [Hello Agility](examples/hello-agility) | Complete Gradle project with a worker handoff, interval callback, remapping and run configuration |
| [Hook example](example-mod/src/main/java/dev/agility/example/ExampleMod.java) | Bootstrap registration, a frame observer and scheduled updates |
| [Instruction tests](loader/src/test/java/dev/agility/loader/InstructionTest.java) | Executable selectors, local capture, redirects and failure paths |

Start with the [mod development guide](docs/mod-development.md) or the [Gradle plugin](gradle-plugin/README.md)

## Build

Install JDK 21 or newer and Python 3.11 or newer
Run from the repository root

```sh
python3 tools/build.py --verify-minecraft
```

The builder compiles the API and loader, runs the tests, checks the API contract and verifies transformed bytecode against the pinned Minecraft client
Dependencies use checksum-verified downloads and local caches
Minecraft code, mappings and assets are excluded from the repository and distributions

| Artifact | Output |
| :--- | :--- |
| Loader | `loader/build/libs/agility-loader-0.1.0.jar` |
| Public API | `api/build/libs/agility-api-0.1.0.jar` |
| Hook example | `example-mod/build/libs/agility-example-0.1.0.jar` |
| Java reference | `build/docs/api/index.html` |

To package the runtime, SDK and Maven repository with an installed Gradle 9.8 distribution

```sh
python3 tools/release.py
```

See [release packaging](docs/releasing.md) for artifacts, checksums and installation

## Documentation

| Guide | Contents |
| :--- | :--- |
| [Launcher integration](docs/launcher-integration.md) | Embed the loader in an existing Minecraft launcher |
| [Mod development](docs/mod-development.md) | API dependencies, descriptors and build paths |
| [API site](docs/api-site) | Open `index.html` locally for searchable guides and the public reference |
| [Transformations](docs/developer-hooks.md) | Selectors, priorities, local capture, redirects and private members |
| [Events and threads](docs/events.md) | Callback timing, render phases and client scheduling |
| [Architecture](docs/architecture.md) | Startup, adapters, class visibility and dependency rules |
| [API stability](docs/api-stability.md) | Contract checks and compatibility policy |
| [Performance costs](docs/performance-costs.md) | Allocation and dispatch behavior |
| [Verification](docs/verification.md) | Completed checks and remaining validation |

## Current scope

Each loader artifact supports the exact Minecraft client version named in its release
Mods written for another loader need a port
Patches outside the release table, dedicated servers and block or item registration are outside the current support scope
Class-loader isolation controls namespace visibility and does not sandbox Java code

Bytecode verification and automated tests cover the loader and development tools
Full desktop gameplay, complete Gradle execution and debugger attachment still need end-to-end validation
There is no published Fabric comparison or measured FPS or power advantage

## License

[Agility Proprietary License 1.0](LICENSE)
Independent mods may use the public API
Code reuse, public forks and modified redistribution require permission under the license
Permitted distributions must include the credit **Inspired by Agility API**

[Third-party notices](THIRD-PARTY-NOTICES.txt)

Agility is an independent project and is not affiliated with Mojang or Microsoft
