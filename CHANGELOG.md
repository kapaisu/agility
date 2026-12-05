# Changelog

## 0.4.0

- UI: `Canvas` draws anti-aliased shapes in fractional GUI units, snapped to real pixels: `rect`
  with one radius or one per corner, `outline`, `circle` and soft `shadow`. `fill` and
  `roundedRect` use the same path, so existing mods get smooth corners unchanged.
- Fonts: `Font` renders TrueType text at the real pixel density with kerning and subpixel
  positioning. `ClientAccess.font` returns the built-in Inter in four weights, with tabular digits,
  or loads a font from bytes. `Canvas.text(Font, ...)` draws it.
- Canvas state: `push`, `pop`, `translate`, `opacity` and `clip`.
- Animation: `Animation` eases to a target and reads the clock, `Spring` follows a moving target,
  `Easing` has standard curves and CSS `cubicBezier`, and `Colors` blends colours.
  `-Dagility.reducedMotion=true` makes them jump to their targets.
- Masks and glyphs share one atlas texture, so a screen batches into a few draw calls and nothing
  is allocated per frame once cached. 1.21 and 1.21.1 batch each shape into one draw and keep soft
  edges that their default shader would cut off.
- `ClientScreen` adds `layout`, `mouseMoved`, `keyReleased`, `pausesGame` and `closesOnEscape`.
  `ClientAccess` adds `mouseX`, `mouseY` and `readImage(byte[])`. `Ui` has an animated toggle and a
  font button.
- `ModContext.config()` returns a typed `Config` stored in the mod's config directory, shared per
  mod and saved atomically on shutdown.
- Item icons draw nothing before a world is loaded. On 26.x they used to crash the game on the title
  screen.
- The API stays compatible: mods built for 0.3.0 run unchanged.

## 0.3.1

- A callback, event listener or method hook that throws a `LinkageError` (`NoClassDefFoundError`,
  `NoSuchMethodError`, `AbstractMethodError`) is now disabled and counted as a failure, like any
  other exception. Before, the error escaped into the game thread. Other errors still propagate.
- The example server mod's descriptor reported version 0.2.0. It now matches the release.
- The API stays compatible: mods built for 0.3.0 run unchanged.

## 0.3.0

- Pictures: `Bitmap` holds ARGB pixels with crop, scale and draw helpers. `ClientAccess.readImage`
  decodes PNG, JPEG, GIF, BMP and TGA on any thread, `picture` uploads a bitmap to the GPU and
  `Canvas.picture` draws it, whole or from a source rectangle.
- `ClientAccess.pickImage` opens the system file picker. On Linux it runs zenity, kdialog, qarma or
  yad and fails with a clear message when none is installed. Windows and macOS use LWJGL's native
  dialogs. On 26.3 it uses SDL's dialog and, on Linux, falls back to those programs.
- `ClientAccess.setCape` and `clearCape` replace the local player's cape. Only that player sees it.
  The skin hook handles both skin layouts, before and from 1.21.9.
- `ClientAccess` adds `status`, `world`, `gameDirectory`, client chat lines, sending chat and
  commands, the clipboard and sounds.
- `ClientScreen` adds `mouseScrolled` and `charTyped`. `Keys` covers letters, digits, function keys,
  editing keys and modifier masks.
- The API stays compatible: mods built for 0.2.0 run unchanged.

## 0.2.0

- Cancelled packet and render listeners and disabled commands release their callbacks. Only their
  counters stay, for `profile.json`, so a mod's cancelled code and data can be garbage collected.
- Minecraft 1.21 to 1.21.10 and 26.1 to 26.2 support, client and dedicated server, alongside 1.21.11 and 26.3.
  Adapters are generated from the official mappings by `tools/adapters.py`. Before 1.21.5 the
  entity render event carries the `Entity` itself, and before 1.21.9 its camera state is null and
  its collector is a `MultiBufferSource`.
- The loader's bundled ASM is relocated to `dev.agility.asm`, because Minecraft 1.21.2 to 1.21.10
  put an older ASM on the game class path that would otherwise shadow it.
- Minecraft 26.3 support alongside 1.21.11, on the client and the dedicated server. One loader JAR
  detects the game version and loads the matching adapter and bridge. Key codes, actions and
  modifiers on 26.3 are translated back to the GLFW values in `Keys`.
- ASM 9.11, so the loader can read Java 25 class files.
- Dedicated server support: `agility-server.jar` unpacks and verifies the official
  server bundle and starts it with Agility in the same JVM.
- Server API: `ServerAccess`, player join and leave events, server stopping, commands with permission
  levels and a server-thread scheduler. Packet events and method hooks work on the server.
- Mod descriptors accept `environment=server` and `environment=*`. Mods for the other side are skipped.
- Server remapping with `remap_mod.py --server`, `runServer` and `debugServer` Gradle tasks and
  `tools/dev_server.py`.
- Example server mod and a live verification that starts a real server, joins it with a headless
  client and checks events, commands, reload and shutdown.
- Method hooks are profiled: calls, sampled mean, maximum, p95 and p99, estimated total time,
  failures, owning mod, target and injection point in `profile.json`.
- Client and server task queues run under a cooperative per-tick time budget (2 ms client, 5 ms
  server, configurable) and report depth, deferrals, overruns and execution time.
- Faster launches: the agent no longer re-verifies Minecraft's signed JAR to read its version and hook
  targets, and reuses validated bytecode when the class loads (agent startup about 350 ms to 120 ms).
- Fixed redirect hooks failing on Java 25 and newer, where ASM could not read the JDK's class files.
- One loader JAR now serves every supported version, replacing the separate per-version builds.

## 0.1.0 release candidate

- Independent Minecraft 1.21.11 client loader with dependency-aware mod loading.
- Tick, frame, input, HUD, world-presence, packet and render callbacks.
- Cancellable method injections, argument and return modifiers, private member
  access, instruction selectors, local capture and redirects.
- Type-checked local writeback, deterministic hook priorities and bounded client
  scheduling.
- Public API contract baseline, full API documentation and callback diagnostics.
- Runtime and developer SDK distributions, static Maven artifacts, checksums and
  build verification metadata.
- Launcher integration guide and headless development launch tooling.
- Standalone mod project with build, remapping, run and debug configuration.
- Standalone metadata-driven installer with atomic file replacement.
- Agility Proprietary License 1.0 with required credits for permitted reuse.

Minecraft server support, other game versions and in-game performance
comparisons are not included in this candidate. Desktop gameplay, full Gradle
execution and additional operating systems remain to be validated.
