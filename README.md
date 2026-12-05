<div align="center">

<img src="https://capsule-render.vercel.app/api?type=soft&color=0:080808,50:181818,100:080808&height=200&text=Agility&fontSize=72&fontColor=FFFFFF&fontAlignY=48&animation=fadeIn"/>

<img src="https://readme-typing-svg.demolab.com?font=JetBrains+Mono&weight=500&size=16&duration=3000&pause=1200&color=BABABA&center=true&vCenter=true&width=750&lines=Independent+Minecraft+Mod+Loader;Native+Modding+API;Deterministic+Scheduling;Runtime+Bytecode+Transformation"/>

<br/>

<img src="https://img.shields.io/badge/Release-0.4.0-FFFFFF?style=flat-square&labelColor=101010"/>
<img src="https://img.shields.io/badge/Java-21%2B-FFFFFF?style=flat-square&labelColor=101010"/>
<img src="https://img.shields.io/badge/Minecraft-1.21.x%20%7C%2026.x-FFFFFF?style=flat-square&labelColor=101010"/>
<img src="https://img.shields.io/badge/Environment-Client-FFFFFF?style=flat-square&labelColor=101010"/>
<img src="https://img.shields.io/badge/Status-Release%20Candidate-FFFFFF?style=flat-square&labelColor=101010"/>

<br/><br/>

<a href="https://github.com/kapaisu/agility/releases">Downloads</a>
&nbsp;&nbsp;&nbsp;
<a href="docs/launcher-integration.md">Launcher Integration</a>
&nbsp;&nbsp;&nbsp;
<a href="docs/mod-development.md">Development</a>
&nbsp;&nbsp;&nbsp;
<a href="docs/api-site">API Reference</a>
&nbsp;&nbsp;&nbsp;
<a href="#build">Build</a>

</div>

---

## Overview

**Agility** is an independent Minecraft mod loader and public API focused on deliberate scheduling, measurable callback cost and precise control over game hooks.

Designed around deterministic execution, dependency-aware mod loading and direct access to Minecraft internals.

This repository contains the loader, dedicated server launcher, public API, launcher integration tools, Gradle development plugin and example mods.

<table>
<tr>
<td><b>Runtime</b></td>
<td>Java</td>
</tr>
<tr>
<td><b>Architecture</b></td>
<td>Independent mod loader</td>
</tr>
<tr>
<td><b>Transformations</b></td>
<td>Runtime bytecode instrumentation</td>
</tr>
<tr>
<td><b>Scheduling</b></td>
<td>Deadline-based callback queue</td>
</tr>
<tr>
<td><b>Environment</b></td>
<td>Minecraft Java Edition, client and dedicated server</td>
</tr>
<tr>
<td><b>Development</b></td>
<td>Gradle plugin and public SDK</td>
</tr>
</table>

## Compatibility

| Minecraft | Java |
|:--|:--|
| 1.21 through 1.21.11 | 21+ |
| 26.1, 26.1.1, 26.1.2, 26.2, 26.3 | 25+ |

One loader artifact serves every listed version on the client and the dedicated server. It detects the game version at startup and loads that version's verified adapter and bridge.

The public API uses Java 21 bytecode across both target generations.

<div align="center">

<a href="https://github.com/kapaisu/agility/releases">
<img src="https://img.shields.io/badge/Download%20Agility-FFFFFF?style=for-the-badge&logo=github&logoColor=000000"/>
</a>

<a href="docs/releases.md">
<img src="https://img.shields.io/badge/Release%20Instructions-181818?style=for-the-badge"/>
</a>

</div>

## Architecture

```text
Minecraft JVM
    |
    +-- Agility Java Agent
            |
            +-- Version Adapter
            |
            +-- Bytecode Transformation
            |
            +-- Dependency Resolution
            |
            +-- Mod Class Loading
            |
            +-- Public API
                    |
                    +-- Events
                    +-- Hooks
                    +-- Scheduling
                    +-- Profiling
                    +-- Client Access
```

Tick callbacks execute through a deadline queue with deterministic hook priorities and dependency ordering.

Ordinary callback exceptions disable the affected callback individually.

## Public API

### Transformations

| System | Capabilities |
|:--|:--|
| Method hooks | Cancellable injections, argument modifiers and return modifiers. |
| Instruction hooks | INVOKE, FIELD, CONSTANT and TAIL selectors. |
| Placement | Ordinals with BEFORE or AFTER injection. |
| Local capture | Explicit JVM slots, type checking and write-back. |
| Redirects | Supported method calls and field operations. |
| Member access | Typed field accessors and method invokers. |

### Events

| Event category | Supported callbacks |
|:--|:--|
| Game | Tick and world presence |
| Rendering | Frame completion and rendering entry hooks |
| Interface | HUD rendering, custom screens, pictures and local player capes |
| UI | Anti-aliased shapes and shadows, TrueType fonts with built-in Inter, clipping, opacity, animation and springs |
| Input | Input callbacks |
| Networking | Packet callbacks |
| Server | Player join and leave, server stopping and commands with permission levels |

### Runtime

- Deadline-based interval scheduling
- Client access to chat, clipboard, sounds, an image file picker, player status and world info
- Typed per-mod settings saved atomically and on shutdown
- Bounded client and server thread handoff queues
- Deterministic callback priorities
- Dependency-aware execution order
- Individual callback failure handling
- Dependency-aware class isolation
- Semantic version dependency validation

### Profiling

- Individual callback execution counts
- Sampled callback timings
- Callback failure reports
- Measurable dispatch and allocation costs

### Development

- Official-name remapping
- Gradle development plugin
- Dedicated build tasks
- Separate Minecraft test instances
- Debugging support
- Public API contract verification

[Explore the API reference](docs/api-site)

## Launcher Integration

Agility can be integrated into an existing Minecraft launcher without replacing its authentication, asset management or launch infrastructure.

Attach the loader to the vanilla Java startup command. The same artifact works for every supported version.

```text
-javaagent:/absolute/path/agility-loader-0.4.0.jar
-Dagility.gameDir=/absolute/path/to/instance
-Dagility.minecraft=1.21.11
```

Preserve the existing Minecraft libraries, main class, assets and authenticated account arguments.

The Minecraft `--gameDir` argument must reference the same instance directory.

### Instance structure

```text
instance/
    agility/
        mods/
```

Native Agility mods belong inside `agility/mods`.

Example mods are not installed automatically.

### Diagnostics

Inspect installed mods before launching Minecraft.

```bash
java -Dagility.minecraft=1.21.11 -jar agility-loader-0.4.0.jar inspect /path/to/instance/agility/mods
```

Inspect loader capabilities.

```bash
java -jar agility-loader-0.4.0.jar capabilities
```

The [launcher integration guide](docs/launcher-integration.md) covers installation, argument handling, version validation, diagnostics and packaging.

## Dedicated Servers

Place `agility-server-0.4.0.jar` next to an official Minecraft `server.jar` and start it instead.

```bash
java -Xmx4G -jar agility-server-0.4.0.jar nogui
```

The server launcher reads the version from the server bundle, unpacks it with SHA-256 checks and starts Minecraft with Agility in the same JVM.

Server mods belong inside `agility/mods`. Mods marked `environment=client` are skipped, so one mod folder can serve both sides.

The [dedicated server guide](docs/server.md) covers server mods, player events, commands and server hooks.

## Mod Development

Compile against the Agility public API without shading it into the finished mod.

Implement `AgilityMod` and register callbacks during initialization.

### Example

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

### Mod descriptor

Add an `agility.mod.properties` file to the root of the compiled JAR.

```properties
id=frame_monitor
version=1.0.0
api=1
minecraft=>=1.21 <26.4
environment=client
entrypoint=example.FrameMonitor
```

### Examples

| Example | Description |
|:--|:--|
| [Hello Agility](examples/hello-agility) | Complete Gradle project with worker handoff, interval callbacks, remapping and run configuration |
| [Hook Example](example-mod/src/main/java/dev/agility/example/ExampleMod.java) | Bootstrap registration, frame observation and scheduled updates |
| [Server Example](example-server-mod) | Player events, commands and a server tick hook |
| [Instruction Tests](loader/src/test/java/dev/agility/loader/InstructionTest.java) | Executable selectors, local capture, redirects and failure paths |

<div align="center">

<a href="docs/mod-development.md">
<img src="https://img.shields.io/badge/Development%20Guide-FFFFFF?style=for-the-badge"/>
</a>

<a href="gradle-plugin/README.md">
<img src="https://img.shields.io/badge/Gradle%20Plugin-181818?style=for-the-badge"/>
</a>

</div>

## Build

### Requirements

| Dependency | Version |
|:--|:--|
| JDK | 25 or newer |
| Python | 3.11 or newer |
| Gradle | 9.8 for release packaging |

Run the following command from the repository root.

```bash
python3 tools/build.py --verify-minecraft --verify-server
```

The build system compiles the public API, loader and every version's bridge, executes automated tests and validates the API contract. It verifies transformed bytecode against every pinned client and server, then starts a real dedicated server for each version and joins it with a headless client.

The loader and 1.21.x bridges target Java 21, and the 26.x bridges need JDK 25 to compile.

Dependencies use checksum-verified downloads and local caches.

Minecraft code, mappings and assets are excluded from the repository and distributed artifacts.

### Build artifacts

| Artifact | Output |
|:--|:--|
| Loader | `loader/build/libs/agility-loader-0.4.0.jar` |
| Server Launcher | `loader/build/libs/agility-server-0.4.0.jar` |
| Public API | `api/build/libs/agility-api-0.4.0.jar` |
| Hook Example | `example-mod/build/libs/agility-example-0.4.0.jar` |
| Server Example | `example-server-mod/build/libs/agility-example-server-0.4.0.jar` |
| Java Reference | `build/docs/api/index.html` |

### Release packaging

With Gradle 9.8 installed, run:

```bash
python3 tools/release.py
```

This packages the runtime, SDK and Maven repository.

See [release packaging](docs/releasing.md) for installation procedures, artifact descriptions and checksums.

## Documentation

| Resource | Description |
|:--|:--|
| [Launcher Integration](docs/launcher-integration.md) | Embed Agility into an existing Minecraft launcher |
| [Mod Development](docs/mod-development.md) | API dependencies, mod descriptors and development workflow |
| [Dedicated Servers](docs/server.md) | Server mods, player events, commands and server hooks |
| [API Reference](docs/api-site) | Searchable documentation and public API reference |
| [Transformations](docs/developer-hooks.md) | Selectors, priorities, local capture, redirects and private members |
| [Events and Threads](docs/events.md) | Callback timing, rendering phases and client scheduling |
| [UI Toolkit](docs/ui.md) | Shapes, fonts, canvas state, animation and screen hooks |
| [Architecture](docs/architecture.md) | Startup, version adapters, class visibility and dependency rules |
| [API Stability](docs/api-stability.md) | Compatibility policies and API contract checks |
| [Performance Costs](docs/performance-costs.md) | Allocation behavior and callback dispatch costs |
| [Verification](docs/verification.md) | Completed verification and remaining validation |
| [Releases](docs/releases.md) | Release artifacts and installation |
| [Release Packaging](docs/releasing.md) | Distribution, packaging and checksums |

Open `docs/api-site/index.html` locally to browse the API documentation.

## Project Status

Agility is currently a release candidate.

| Component | Status |
|:--|:--|
| Public API | Implemented |
| Mod loading | Implemented |
| Runtime transformations | Implemented |
| Version-specific adapters | Implemented |
| Automated tests | Covered |
| Bytecode verification | Covered |
| Dedicated servers | Covered by live runs on every supported version |
| Full desktop gameplay | Pending end-to-end validation |
| Complete Gradle execution | Pending end-to-end validation |
| Debugger attachment | Pending end-to-end validation |
| Comparative performance benchmarks | Not published |

### Current scope

- The loader supports every version in the compatibility table, on the client and the dedicated server
- Mods written for other loaders require a port
- Singleplayer's integrated server does not run server mods yet
- Block and item registration are outside the current support scope
- Class-loader isolation controls namespace visibility and does not sandbox Java code
- No measured FPS or power advantage over Fabric has been published

## Credits

Created by kapaisu, X/Mishka and Zyehacker. See [CREDITS.md](CREDITS.md).

## License

Agility is distributed under the [Agility Proprietary License 1.0](LICENSE).

Independent mods may use the public API.

Code reuse, public forks and modified redistribution require permission under the license.

Permitted distributions must include the following credit:

```text
Inspired by Agility API
```

See [Third-party Notices](THIRD-PARTY-NOTICES.txt) for bundled dependencies and their respective licenses.

---

<div align="center">

<img src="https://skillicons.dev/icons?i=java,gradle,python,git&theme=dark"/>

<br/><br/>

<b>Agility</b>

<br/>

<sub>Independent Minecraft Mod Loader and API</sub>

<br/>

<sub>Not affiliated with Mojang or Microsoft</sub>

<br/><br/>

<img src="https://capsule-render.vercel.app/api?type=waving&color=0:080808,50:303030,100:080808&height=100&section=footer"/>

</div>
