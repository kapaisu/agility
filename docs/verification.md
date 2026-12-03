# Verification

The base builder checks the public API and loader on Java 21
The 26.x bridges are compiled and linked using Java 25

```sh
python3 tools/build.py --verify-minecraft
```

## Checks

| Check | Coverage |
| :--- | :--- |
| Java tests | Scheduling, dependencies, class isolation, thread contracts and executable bytecode hooks |
| Python tests | Installation, remapping, API compatibility, development launch planning and release integrity |
| API compatibility | Contract 1 checked across 49 public types |
| Packaged agent | Example mod loaded through its own class loader in a separate JVM |
| Real client | Seven transformed Minecraft classes verified with `-Xverify:all` |
| Bridge linkage | 117 field and method references resolved against actual game classes |
| Documentation | Javadoc generated with documentation errors treated as failures |

Minecraft verification loads classes without initializing the game or opening a window
The build prepares the pinned official client and mappings locally
These files are excluded from source and distribution artifacts

The Gradle plugin compiles against Gradle 9.8 with Java lint warnings treated as errors
Version-specific verification runs the selected agent against actual target classes with `-Xverify:all` and checks bridge references
The complete Gradle build, game launch and debugger attachment remain pending end-to-end validation

## Remaining validation

| Area | Required check |
| :--- | :--- |
| Gameplay | Launch to the title screen, enter worlds and exercise client, input and rendering callbacks |
| Integration | Launch from an existing launcher with a legitimate authenticated game session |
| Gradle | Build a mod, launch its development client and attach an IDE debugger |
| Platforms | Repeat installation and gameplay on each supported operating system |
| Performance | Compare startup, memory and frame times under equivalent game workloads |

The [benchmark guide](benchmarking.md) documents the recorded transformation diagnostic and comparison harness
There is no live Fabric comparison or measured FPS or power advantage
