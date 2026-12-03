# Agility Gradle development plugin

The local `dev.agility.mod` plugin prepares the API/named game workspace, generates a native descriptor, compiles/remaps a mod, and defines client run/debug tasks. It uses Agility's pinned official-mapping tooling; no other loader is required. Java 21+, Python 3.11+ and Gradle 9.8 are the development baseline.

In your mod's `settings.gradle`:

```groovy
pluginManagement {
    includeBuild('/absolute/path/to/agilityapi/gradle-plugin')
}
rootProject.name = 'my-mod'
```

In `build.gradle`:

```groovy
plugins { id 'dev.agility.mod' }
version = '1.0.0'
agility {
    homeDirectory = file('/absolute/path/to/agilityapi')
    modId = 'my_mod'
    entrypoint = 'example.MyMod'
    // bootstrap = 'example.MyBootstrap'
    // dependencies = 'shared_library@^1.0.0'
    // javaHome = '/usr/lib/jvm/java-21-openjdk'
    // runDirectory = layout.projectDirectory.dir('run')
    // debugPort = 5005
    // debugSuspend = true
}
```

Add Java source under `src/main/java` and normal resources under `src/main/resources`. The plugin generates `agility.mod.properties`; do not also supply that file yourself. Named game classes and runtime libraries are compile-only dependencies; they are not bundled into your mod.

`gradle build` produces `build/libs/my-mod-1.0.0.jar` for installation. The `-dev.jar` contains named references and is rejected by the loader/launcher. Tasks: `prepareAgility`, `generateAgilityDescriptor`, `remapAgilityJar`, `runClient`, `debugClient`. Mapping aliases use the format in [developer hooks](../docs/developer-hooks.md).

The SDK defaults to its selected release target
Use Java 21 for 1.21.11 or Java 25 for 26.3
Set `minecraftVersion` to an available target when using a full source checkout and build that target loader before running its client The plugin is for local development: publication, automatic mod dependency downloads and configuration-cache support are not provided yet.

The plugin source compiles against Gradle 9.8 with Java 21 and lint warnings treated as errors. `pluginSmoke` applies the plugin with ProjectBuilder and exercises descriptor and task configuration. The direct remapping pipeline is covered by executable bytecode tests. Full Gradle builds remain pending end-to-end validation.

## Run and debug

Build the Agility loader in `homeDirectory` once before running a development client. `gradle runClient` builds/remaps your mod, prepares a separate development instance under the mod project's `run/`, installs the runtime mod under a stable filename and starts Minecraft. Downloads are checksum-verified and reuse local Minecraft caches. Existing launcher instances and worlds are separate. The development instance remains outside `build/` so Gradle `clean` does not delete its worlds; add `/run/` to your project's ignore file.

`gradle debugClient` adds JDWP bound to `127.0.0.1:5005` and waits for debugger attachment before game main starts. Attach an IDE remote JVM debugger to that address; mod class names and line tables remain available after remapping. Set `debugSuspend = false` to launch without waiting. Arbitrary game-source stepping is not remapped back to named sources by this plugin.

The underlying command generator can be verified without launching a window or debugger:

```sh
python3 /path/to/agilityapi/tools/dev_client.py --state-dir /path/to/mod/run \
  --mod /path/to/mod/build/libs/my-mod-1.0.0.jar \
  --java /usr/lib/jvm/java-21-openjdk/bin/java --debug --print-command
```

The helper refuses an already-running instance and unmapped development artifacts. A stable `agility-development.jar` avoids duplicate IDs across project version changes. It preserves the development mod's disabled state and rejects launching it until enabled. This is still a local singleplayer development profile, without Microsoft authentication.

To compile the plugin without starting a Gradle daemon, using a local Gradle 9.8.0 distribution:

```sh
python3 tools/build_plugin.py --java-home /usr/lib/jvm/java-21-openjdk
# Optional ProjectBuilder smoke check:
python3 tools/build_plugin.py --java-home /usr/lib/jvm/java-21-openjdk --smoke
```

The run and debug command generator has fixture tests and can export a validated Minecraft launch plan. Full Gradle task execution and live IDE attachment remain pending end-to-end validation.
