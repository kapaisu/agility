# Loader architecture

Agility consists of a standalone Java startup agent, public API, game bridge and developer tooling. It has no dependency on another mod loader.

## Startup

1. Select a bundled adapter by `agility.minecraft` and the runtime namespace. Unsupported combinations fail before game startup.
2. Read native mod descriptors, check API/game compatibility, versioned required/optional dependencies and conflicts, then compute deterministic dependency order. Duplicate IDs and dependency cycles fail with diagnostics.
3. Index each mod JAR without executing mod code. Reject bundled reserved/runtime classes, external manifest classpaths and ambiguous classes in a mod's visible dependency graph.
4. Create one class loader per mod. Run optional bootstrap entrypoints in dependency order, then freeze method-hook registration. Hooks use explicit priorities with stable dependency/registration-order ties.
5. Validate built-in and developer hook signatures against actual runtime resources. Reject already-loaded targets. Install the transformation pipeline.
6. Write startup compatibility diagnostics. After the first completed client tick, create the game bridge and initialize normal mod entrypoints in dependency order. Dispatch client/render callbacks on the game thread; packet callbacks run on their method caller with thread-safe metrics.
7. On JVM shutdown, write the callback report atomically and close mod JAR loaders.

## Version adapters

`loader/src/main/resources/dev/agility/adapters/index.properties` lists supported adapters. Each adapter resource holds runtime class/method symbols. The transformation code reads these symbols instead of embedding obfuscated names throughout the loader. Branding and profile metadata use the selected adapter's version.

The current transformer implements the 1.21.11 hook shapes, and its typed bridge is compiled/remapped against pinned official Minecraft mappings. Porting requires verified symbols, compatible transformation shapes and a bridge compiled for the new game's API. Merely adding a version to the index does not port Minecraft. The release targets are **1.21.11 official/client** and **26.3 official/client**, distributed as separate loader builds
The 26.3 client is unobfuscated and uses its own bridge for the newer GUI, SDL input and render entry signatures

Inspect available adapters or validate a mod directory without starting Minecraft:

```sh
java -jar loader/build/libs/agility-loader-0.1.0.jar adapters
java -jar loader/build/libs/agility-loader-0.1.0.jar inspect run/instance/agility/mods
```

Launchers can run this validation before constructing an Agility launch command. Inspection checks metadata, dependency/class visibility and packaging without running mod entrypoints; developer target validation happens in the agent with the actual game classpath.

## Class and resource visibility

Each mod loads its own classes and can import classes/resources from declared required or installed optional dependencies, including transitive dependencies. A dependency's classes are defined once by its owning loader. Two unrelated mods can use different private versions of the same library. Two visible providers for the same class are ambiguous and cause startup validation to fail, rather than choosing silently based on filename.

The Agility API and vanilla runtime retain shared class identity. Mods must use compile-only API/game dependencies and relocate conflicting bundled runtime libraries. Mod resources are searched locally, then through declared dependencies, then through the runtime. Initialization, bootstrap and callback invocation set the mod's thread context class loader and restore the caller's context afterward.

The JARs are not appended to the system loader. Mods cannot accidentally import an unrelated mod merely because both were installed. A mod can deliberately use reflection, native code or other JVM mechanisms; this system is **not a security sandbox**. Trusted Java code in one process retains access to files, networking and process APIs. No permission or malware-containment claim is made.

## Dependency policy

One installed version per mod ID keeps the load set explicit. The resolver validates the full installed dependency graph, including range intersections imposed by different dependents, and rejects incompatible installed versions. It does not contact repositories, select a subset of duplicate JARs or automatically remove conflicts. Optional dependencies may be absent; if present, their version requirements and ordering apply.

Version precedence follows [Semantic Versioning](https://semver.org/spec/v2.0.0.html), with documented one/two-component legacy shorthand. Loader delegation/resources build on [Java's URLClassLoader](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/net/URLClassLoader.html). Namespace isolation and security isolation are separate concerns.

## Performance boundaries

Tick callbacks use a deadline queue; frame/input/HUD/world listeners use arrays replaced only on registration/cancellation. World-presence callbacks fire only on a join/leave transition. Method hooks dispatch through an indexed callback array. Mod class/resource indexing happens during startup. Cancellable injections allocate a call context and boxed arguments, while value modifiers can box primitives. Packet event counts/timing use atomic counters because network methods can execute concurrently. Event records are created only when the corresponding channel has listeners.

Sampling reports cover registered `ModContext` work, including world events and callback scope changes. They exclude arbitrary mod computation, bootstrap/developer method-hook callbacks, vanilla, GPU work and power usage. No game FPS or energy improvement has been established. Real workload benchmarks remain necessary.
