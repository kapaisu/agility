# Mod development

Agility API-only mods can use Java 21 bytecode
Mods that compile against Minecraft 26.x classes need a Java 25 development toolchain

Agility mods are client JARs with an entrypoint and a root descriptor
The public namespace is `dev.agility.api`
Loader, bridge and bundled ASM implementation classes are not supported mod APIs

## Compile against the API

Build Agility first

```sh
python3 tools/build.py --verify-minecraft
```

For an API-only mod, add the API JAR as a compile-only dependency

```groovy
dependencies {
    compileOnly files('/path/to/agility/api/build/libs/agility-api-0.3.1.jar')
}
```

Do not include that JAR inside your mod
The loader supplies it at runtime
API-only mods do not need Minecraft classes on the compiler classpath

The API contract is shared between every supported version
An API-only mod can declare a range such as `minecraft=>=1.21 <26.4` and run on all of them
A mod that references Minecraft classes needs a remapped build for each 1.21.x version, because the obfuscated names change with every release

## Start from a working project

The [Hello Agility project](../examples/hello-agility) uses the local development plugin
It demonstrates a worker task, client-thread handoff and an interval callback

```sh
cd examples/hello-agility
gradle build
gradle runClient
```

Use `gradle debugClient` to wait for a debugger on `127.0.0.1:5005`
The development instance has its own directory under the example's `run` folder
These commands use a local singleplayer development profile
Production launcher integrations must provide their own authenticated game session

The [plugin guide](../gradle-plugin/README.md) documents configuration, generated metadata and current validation limits

## Entrypoint

Implement `AgilityMod` and register callbacks inside `onInitialize`
Initialization runs after the first completed client tick, or the first server tick on a dedicated server, in dependency order

```java
package example;

import dev.agility.api.AgilityMod;
import dev.agility.api.ModContext;

public final class Example implements AgilityMod {
    @Override
    public void onInitialize(ModContext context) {
        context.everyTicks("status", 100, tick ->
                System.out.println("[Example] Client tick " + tick));
    }
}
```

## Descriptor

An API-only mod built without the plugin needs `agility.mod.properties` at the JAR root
The plugin generates this file itself

```properties
id=example_mod
version=1.0.0
api=1
minecraft=>=1.21 <26.4
environment=client
entrypoint=example.Example
```

Set `environment` to `client`, `server` or `*`
Mods for the other side are skipped
See [dedicated servers](server.md) for server mods, player events and commands

Add `bootstrap=example.Bootstrap` for an `AgilityBootstrap` entrypoint that registers startup transformations
Bootstrap code must not load Minecraft classes before registration completes
See [developer hooks](developer-hooks.md)

## Dependencies

```properties
depends=shared_library@>=1.0.0 <2.0.0
optional=extra_widgets@^1.0.0
conflicts=old_widgets@<2.0.0
```

Required dependencies must be installed and compatible
Optional dependencies are checked and initialized first when present
Conflicts reject the matching installed versions
Agility validates installed JARs and does not download dependencies or select between duplicate versions

Version ranges support exact versions, comparators, caret, tilde and alternatives
Each mod sees its own classes and declared dependencies through a dedicated class loader
See [architecture](architecture.md) for transitive visibility and reserved classes

## Minecraft references

Use the named workspace when a mod needs native game types
The development plugin prepares official readable mappings and remaps the runtime JAR
The standalone command is also available

```sh
python3 tools/remap_mod.py /path/to/mod-dev.jar /path/to/mod.jar --minecraft 1.21.11
python3 tools/remap_mod.py /path/to/mod-dev.jar /path/to/mod-server.jar --minecraft 1.21.11 --server
```

Minecraft 26.x ships readable names, so remapping there only marks the descriptor as runtime

The remapper rewrites class, member and descriptor references plus explicit target aliases
It does not rewrite arbitrary strings or reflection names
Never distribute Minecraft code or full mappings inside a mod

## Install and inspect

Copy the runtime JAR to `<game directory>/agility/mods` and restart Minecraft
Artifacts ending in `-dev.jar` are for compilation and debugging only

```sh
java -Dagility.minecraft=1.21.11 -jar loader/build/libs/agility-loader-0.3.1.jar inspect /path/to/instance/agility/mods
```

Use [event contracts](events.md) for callback timing and thread ownership
Open `docs/api-site/index.html` locally for searchable guides and public types
The direct builder also generates the full Java reference under `build/docs/api`
