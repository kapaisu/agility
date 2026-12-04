# Verification

Latest local run on Linux with OpenJDK 27, compiling the loader and the 1.21.x bridges for Java 21 and the 26.x bridges for Java 25

## Build checks

| Check | Result |
| :--- | :--- |
| Java tests | 91 passed |
| Python tests | 57 passed |
| API compatibility | API contract 1 checked across 56 public types |
| Packaged agent | Example mod loaded and executed in a separate JVM |
| Minecraft transformations | For every version from 1.21 to 1.21.11 and 26.1 to 26.3, seven real client classes and four real server classes passed bytecode verification |
| Bridge linkage | 1.21 to 1.21.8: 112 client and 77 server references; 1.21.9 and 1.21.10: 119 and 77; 1.21.11: 119 and 80; 26.1 to 26.1.2: 132 and 80; 26.2: 133 and 80; 26.3: 136 and 80. All resolved against the actual game runtime |
| Dedicated server | Real servers for all 17 versions started through `agility-server.jar`; a headless client joined, received the greeting and ran `/agility`; console command, `/reload`, packet events, the `server.tick` hook and shutdown checked |
| 26.x clients | 26.1, 26.1.1, 26.1.2 and 26.2 launched into a singleplayer world with test mods: all seven client hook classes installed, both mods ran, a HUD callback drew in the world and a key callback opened a custom screen. 26.3 reached the title screen with every hook installed; joining a world on 26.3 was not tested |
| 1.21.x clients | Every release from 1.21 to 1.21.10 launched into a singleplayer world with test mods: all seven client hook classes installed, both mods ran, a HUD callback drew in the world and a key callback opened a custom screen |
| Java compilation | Java 21 target with lint warnings treated as errors |
| API reference | Javadoc generated with documentation errors treated as failures |

Repeat the checks from the repository root

```sh
python3 tools/build.py --verify-minecraft --verify-server
```

The builder uses the pinned clients and servers for every supported version, and the official 1.21.x mappings
Verification loads transformed classes with `-Xverify:all` without initializing Minecraft
Minecraft 1.21.2 to 1.21.10 ship their own ASM, so the loader carries ASM relocated to `dev.agility.asm`
Game code and mappings are downloaded during preparation and excluded from published artifacts

## Coverage

Loader tests execute dependency resolution, class isolation, callback scheduling, failure handling and hook ordering
Transformation tests execute cancellation, argument and return changes, instruction selection, local capture, write-back and redirect fallback against bytecode fixtures
Additional transformations are verified against the real client

## Remaining validation

| Area | Required check |
| :--- | :--- |
| Gameplay | Play longer sessions and exercise packet and rendering callbacks in a running game |
| Integration | Launch from an existing launcher with a legitimate authenticated game session |
| Server | Run an online-mode server with real clients, long uptime and a hosting panel; launch on Windows |
| Gradle | Run the complete mod build, client launch and debugger attachment |
| Installation | Test the generated version in the official Minecraft Launcher |
| Platforms | Repeat installation and gameplay on each supported operating system |
| Performance | Compare startup, memory and frame times under equivalent game workloads |

The [benchmark guide](benchmarking.md) describes the comparison harness and the recorded transformation diagnostic
No live Fabric comparison, in-game FPS improvement or power reduction has been measured
