# Dedicated servers

Agility runs on the official Minecraft 1.21 to 1.21.11 and 26.1 to 26.3 dedicated servers with the same loader, mod descriptors, scheduling and profiling as the client. Server mods use the public API and never need Minecraft classes unless they install method hooks.

## Run a server

Put `agility-server-0.3.0.jar` next to the official `server.jar` and start it instead of `server.jar`:

```sh
java -Xmx4G -jar agility-server-0.3.0.jar nogui
```

Arguments after the JAR go to Minecraft unchanged. Server mods go in `agility/mods`, configuration in `agility/config/<mod id>` and the callback report in `agility/profile.json`.

The launcher unpacks `server.jar` the same way the vanilla bundler does, into `versions/` and `libraries/`, checking every file against the SHA-256 listed in the bundle. It then puts those JARs on the system class path, starts Agility in the same JVM and calls Minecraft's own main class. Hosting panels that only let you choose the JAR name work as long as the server JAR is named `server.jar` or `-Dagility.serverJar=<path>` is set.

`java -jar agility-loader-0.3.0.jar server nogui` does the same thing with the loader JAR. Advanced setups can also put the unpacked server and libraries on the class path themselves and use `-javaagent:agility-loader-0.3.0.jar`; the agent picks the server side when the client main class is absent, or when `-Dagility.environment=server` is set.

The launcher reads the game version from the server bundle and loads the matching adapter and bridge. Minecraft 26.x needs Java 25. Its default `server.properties` turns the whitelist on, unlike 1.21.x, so add players to the whitelist or set `white-list=false`.

Check a mod folder without starting the server:

```sh
java -jar agility-loader-0.3.0.jar inspect agility/mods server
```

## Mod descriptor

```properties
id=my_server_mod
version=1.0.0
api=1
minecraft=>=1.21 <26.4
environment=server
entrypoint=example.MyServerMod
```

`environment` is `client`, `server` or `*`. Mods for the other side are skipped with a log line, so one mod folder can be shared between a client and a server. A `*` mod runs on both sides and should only use the public API. Check `context.environment()` before calling side-specific methods.

## Server API

```java
public final class MyServerMod implements AgilityMod {
    @Override public void onInitialize(ModContext context) {
        ServerAccess server = context.server();
        context.onPlayerJoin("greet", player -> server.message(player.id(), "Welcome, " + player.name()));
        context.onPlayerLeave("log", player -> System.out.println(player.name() + " left"));
        context.everyTicks("autosave-notice", 20 * 60 * 5, tick -> server.broadcast("Saving soon"));
        context.registerCommand("spawn", 0, (source, arguments) -> source.reply("Spawn is at 0, 64, 0"));
        context.registerCommand("restart", 3, (source, arguments) -> server.runCommand("stop"));
        context.onServerStopping("flush", () -> System.out.println("Saving my data"));
    }
}
```

| Method | Behaviour |
| --- | --- |
| `server()` | `ServerAccess`: tick count, average tick time, players, MOTD, broadcast, private messages, kicks and console commands |
| `everyTicks` | Runs on server ticks, at the end of `MinecraftServer.tickServer` |
| `onPlayerJoin` | After the player is fully placed in the world |
| `onPlayerLeave` | Before the player is removed, so the `PlayerView` still has a position and dimension |
| `onServerStopping` | At the start of `MinecraftServer.stopServer`, before worlds are saved |
| `registerCommand` | `/name` with an optional free-text argument string; permission level 0 to 4 |
| `serverScheduler()` | Thread-safe handoff to the server thread from network or worker threads |
| `onPacket` | Every server connection; inbound and outbound packets |

Mods initialise on the server thread at the start of the first server tick, after the world has loaded. Client-only methods such as `client()`, `onHud`, `onKey` and the render events throw `UnsupportedOperationException` on a server.

### Commands

A command registers a literal with an optional greedy string argument, so `/spawn`, `/spawn home` and `/spawn a b c` all reach the callback with `arguments` set to `""`, `"home"` and `"a b c"`. Use `source.reply` and `source.fail` to answer; `source.player()` is empty for the console and command blocks. Permission level 0 is everyone; 2 matches command blocks and 4 is the server owner.

A command that throws reports the error to the sender, counts as a failure in `profile.json` and stays registered. Command names must be unique across mods and cannot replace a vanilla command. Commands survive `/reload`. Closing the subscription disables the command; it disappears from the tree at the next reload.

## Threads

| API/callback | Thread |
| --- | --- |
| Initialization, ticks, player events, stopping, commands | Minecraft server thread |
| `ServerAccess` calls | Server thread; other threads throw before touching the game |
| `onPacket` | Network event loop or the sending thread |
| `serverScheduler().execute` | Queues for the next server tick |

## Method hooks on the server

Bootstrap entrypoints work exactly as on the client. `context.resolveMethod("server.tick")` returns `MinecraftServer.tickServer`. Other targets come from the mod's own `agility.targets.properties`, written with readable Mojang names and remapped with the server mappings:

```sh
python3 tools/remap_mod.py build/libs/my-mod-dev.jar build/libs/my-mod.jar --server --minecraft 1.21.11
```

On 1.21.x the client and the dedicated server are obfuscated differently, and the names change with every release, so a mod that references Minecraft classes or targets needs one JAR per side and per version. Minecraft 26.3 ships readable names, so `remap_mod.py --minecraft 26.3` only marks the descriptor; a JAR that references Minecraft classes still needs one build per Minecraft version. The remap tool writes `mappings=server` into the descriptor and the loader refuses a JAR remapped for the other side.

## Development

With the Gradle plugin set `environment = 'server'` and run:

```sh
gradle runServer      # build, remap and start a local server in run-server/
gradle debugServer    # same, waiting for a debugger on 127.0.0.1:5005
```

Accept the Minecraft EULA once with `acceptEula = true`, or by editing `run-server/eula.txt`. Without Gradle, `python3 tools/dev_server.py --state-dir run-server --mod build/libs/my-mod.jar` does the same.

`example-server-mod` is a complete server mod with a join greeting, a `/agility` command, a periodic report and a bootstrap hook on `server.tick`.

## Scope

Only the dedicated server is supported. Singleplayer worlds run an integrated server inside the client, and server events, commands and `ServerAccess` are not available there yet. Plugins written for Bukkit, Spigot or Paper, and mods for other loaders, need a port.
