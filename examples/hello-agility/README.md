# Hello Agility standalone mod

This is a complete local Gradle mod project. The included plugin is referenced relative to this checkout. It can be copied to its own repository by changing `includeBuild` in `settings.gradle` and `homeDirectory` in `build.gradle` to your Agility checkout paths.

Build Agility first with Java 21:

```sh
python3 tools/build.py --java-home /usr/lib/jvm/java-25-openjdk
cd examples/hello-agility
# Use a locally installed Gradle 9.8 distribution:
gradle build
gradle runClient
# Or wait for an IDE debugger on 127.0.0.1:5005:
gradle debugClient
```

The runtime mod is `build/libs/hello-agility-1.0.0.jar`. The `-dev.jar` is for readable-name development and cannot be installed into the official runtime. The plugin remaps even this API-only example so the descriptor follows the same build path as mods using Minecraft types. See the [plugin guide](../../gradle-plugin/README.md) for readable game names and launch configuration.

The example reads optional `run/instance/agility/config/hello_agility/message.txt` on a short-lived background virtual thread, then queues the resulting message onto the client thread. It prints a status every 200 ticks. Work queued to the client never runs immediately and must not be waited on by blocking that client thread. No game classes or state are accessed from its worker.

The direct root build compiles this source and verifies the remapper separately. Full Gradle task execution and interactive game debugging still need end-to-end validation. Agility HUD demonstrates custom screens, keyboard input and HUD editing.
