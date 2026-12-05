const escapeHtml = value => String(value).replaceAll("&", "&amp;").replaceAll("<", "&lt;").replaceAll(">", "&gt;").replaceAll('"', "&quot;");
const arrow = '<svg viewBox="0 0 20 20" aria-hidden="true"><path d="M4 10h12m-5-5 5 5-5 5"/></svg>';
const code = (label, value) => `<div class="code-block"><div class="code-toolbar"><span>${escapeHtml(label)}</span><button type="button" class="copy-code" aria-label="Copy ${escapeHtml(label)}">Copy</button></div><pre><code>${escapeHtml(value)}</code></pre></div>`;
const section = (id, title, body) => `<section class="article-section" id="${id}"><h2><a href="#${currentPage}~${id}">${title}</a></h2>${body}</section>`;
const table = (headings, rows) => `<div class="table-wrap"><table><thead><tr>${headings.map(h => `<th scope="col">${h}</th>`).join("")}</tr></thead><tbody>${rows.map(row => `<tr>${row.map(cell => `<td>${cell}</td>`).join("")}</tr>`).join("")}</tbody></table></div>`;
const typeLink = name => `<a class="inline-type" href="#type:${name}">${name}</a>`;
let currentPage = "getting-started";
let mode = "guides";
let outlineObserver;
const guides = [
  { id: "getting-started", name: "Getting started", group: "Introduction", description: "Build and run a native Agility mod.", source: "../../examples/hello-agility/README.md", render() {
    return `<h1>Getting started</h1><p class="lead">Build your first mod with the Agility API.</p><p>Agility loads native Java mods on the client and the dedicated server and provides callbacks, custom screens and startup bytecode hooks. The included Hello Agility project is a complete starting point.</p>` +
    section("requirements", "Requirements", `<ul class="requirements"><li><strong>Java 25</strong><span>Compiler, and the runtime for Minecraft 26.1 to 26.3; 1.21.x runs on Java 21</span></li><li><strong>Python 3.11 or later</strong><span>Build and workspace tooling</span></li><li><strong>Gradle 9.8</strong><span>Standalone mod project</span></li><li><strong>Minecraft 1.21 to 1.21.11 or 26.1 to 26.3</strong><span>Client and dedicated server</span></li></ul>`) +
    section("build-agility", "Build Agility", `<p>From the Agility checkout, run the direct builder. It compiles the API, loader and bundled mods, then runs the project checks.</p>${code("Terminal", "python3 tools/build.py --java-home /usr/lib/jvm/java-25-openjdk")}<p class="subtle">Use your JDK installation path, or omit the option to use Java from your environment.</p>`) +
    section("project", "Open the example project", `<p>The standalone project is included in the checkout. Its settings file points to the local development plugin.</p>${code("settings.gradle", "pluginManagement { includeBuild('../../gradle-plugin') }\nrootProject.name = 'hello-agility'")}${code("build.gradle", "plugins { id 'dev.agility.mod' }\nversion = '1.0.0'\nagility {\n    homeDirectory = file('../..')\n    modId = 'hello_agility'\n    entrypoint = 'example.HelloAgility'\n}")}<p>The plugin generates the mod descriptor, prepares readable game mappings and produces the remapped runtime JAR.</p>`) +
    section("entrypoint", "The mod entrypoint", `<p>Implement ${typeLink("AgilityMod")} and register callbacks in <code>onInitialize</code>. This registration comes from the bundled Hello Agility source:</p>${code("HelloAgility.java excerpt", 'context.everyTicks("status", 200, tick ->\n        System.out.println("[Hello Agility] " + message + " | FPS " + context.client().fps()));')}<p>The example loads <code>message.txt</code> on a worker and hands its result to the client scheduler. <a href="../../examples/hello-agility/src/main/java/example/HelloAgility.java">Read the complete entrypoint</a>.</p>`) +
    section("run", "Build and run", `${code("Terminal", "cd examples/hello-agility\ngradle build\ngradle runClient")}<p>Use the runtime JAR from <code>build/libs</code>. Artifacts ending in <code>-dev.jar</code> contain named references and cannot be installed in the official runtime.</p><div class="notice"><strong>Current scope</strong><p>Agility is an experimental loader for the client and the dedicated server. Mods written for other loaders require a port. Full Gradle launch and debugger behavior still need desktop validation.</p></div>`);
  }},
  { id: "runtime", name: "Mod lifecycle", group: "Introduction", description: "Initialization, subscriptions and class loading.", source: "../../README.md", render() {
    return `<h1>Mod lifecycle</h1><p class="lead">How Agility initializes mods and dispatches their work.</p>` +
    section("initialization", "Initialization", `<p>Mods initialize after the client's first completed tick, or at the start of the first server tick on a dedicated server, in dependency order. Required dependencies and installed optional dependencies initialize first. ${typeLink("ModContext")} exposes registration, client access, installed mod metadata and the mod's configuration directory.</p>`) +
    section("subscriptions", "Subscriptions", `<p>Recurring callback registrations return a ${typeLink("Subscription")}. Call <code>close()</code> to stop future dispatch. Names must be unique within a mod, even after cancellation.</p><p>Registration belongs on the client thread. Already-running event callbacks may complete after their subscription closes.</p>`) +
    section("failures", "Failures", `<p>An ordinary callback exception disables the failing callback and logs it once. Other callbacks continue. Initialization failures and JVM errors remain fatal.</p>`) +
    section("isolation", "Class loading", `<p>Each mod has a dependency-aware class loader. It sees its own classes, declared dependencies and the game runtime. Unrelated mods may use separate versions of private libraries.</p><p>Compile against Agility without bundling its API or loader classes. Class loading provides namespace isolation; installed Java mods retain the process user's privileges.</p>`) +
    section("dependencies", "Dependencies", `<p>Descriptors support required, optional and conflicting mod dependencies with SemVer constraints. One installed version is allowed per mod ID. Agility validates installed dependencies; it does not download them.</p>`);
  }},
  { id: "callbacks", name: "Client callbacks", group: "Client", description: "Ticks, frames, keyboard input and world presence.", source: "../../api/src/main/java/dev/agility/api/ModContext.java", render() {
    return `<h1>Client callbacks</h1><p class="lead">Run work at the point and frequency it needs.</p>` +
    section("registration", "Registration", `<p>Use ${typeLink("ModContext")} during initialization. Tick, frame, keyboard and world-presence callbacks run on the client thread.</p>${table(["Registration", "Behavior"], [["<code>everyTicks</code>", "First runs after the requested interval. Client ticks continue in menus."], ["<code>afterFrame</code>", "Runs after the frame method returns. Use a render callback for drawing."], ["<code>onKey</code>", "Runs before vanilla input handling. Return true to consume the event."], ["<code>onHud</code>", "Draws during HUD extraction using a callback-scoped Canvas."], ["<code>onWorldChange</code>", "Reports world join and leave transitions after a tick."]])}`) +
    section("scheduling", "Tick scheduling", `<p>Tasks are ordered by deadline. Equal deadlines preserve registration order. Missed wall-clock time does not produce callback catch-up bursts.</p><p>Choose intervals for the work being done. Agility does not automatically throttle gameplay logic.</p>`) +
    section("input", "Keyboard input", `<p>${typeLink("KeyCallback")} receives key, scancode, action and modifier values. ${typeLink("Keys")} defines the supported named constants, including <code>RIGHT_SHIFT</code>, <code>PRESS</code> and <code>RELEASE</code>.</p><p>The bundled HUD uses Right Shift to open and close its screen. <a href="../../hud-mod/src/main/java/dev/agility/hud/HudMod.java">Read its input registration</a>.</p>`) +
    section("reference", "Related types", `<div class="reference-list">${["ModContext", "Subscription", "TickCallback", "KeyCallback", "Keys", "WorldCallback", "ClientAccess"].map(name => `<a href="#type:${name}"><span>${name}</span>${arrow}</a>`).join("")}</div>`);
  }},
  { id: "events", name: "Packet and render events", group: "Client", description: "Event phases, packet cancellation and native values.", source: "../../docs/events.md", render() {
    return `<h1>Packet and render events</h1><p class="lead">Observe network operations and rendering entry points.</p>` +
    section("packets", "Packet events", `<p><code>onPacket</code> receives a ${typeLink("PacketEvent")} with a connection, native packet and outbound flag. Return true to cancel the operation and stop later listeners.</p><p>Inbound callbacks run at the typed network handler entry, normally on Netty's event loop. Outbound callbacks run on the sending method's caller. These callbacks may run concurrently.</p><div class="notice"><strong>Client state</strong><p>Do not read the world or UI from a network callback. Use the client scheduler to hand off immutable data.</p></div>`) +
    section("cancellation", "Packet cancellation", `<p>Cancelling a receive skips its handler. Cancelling a send skips queueing and does not invoke its completion listener. Cancellation does not replace the packet.</p>`) +
    section("rendering", "Rendering phases", `${table(["Event", "Phase"], [[typeLink("WorldRenderEvent"), "Entry to the world renderer."], [typeLink("EntityRenderEvent"), "Before entity render-state submission."]])}<p>These events run on the render thread, which is the client thread in the current adapter. Entity values are render states, not live entities. There is no after-GPU phase or high-level 3D Canvas.</p>`) +
    section("native-values", "Native values", `<p>Native event fields use <code>Object</code> so API-only mods do not need Minecraft on their compile classpath. Use the named development workspace and remapping when working with game types.</p>`);
  }},
  { id: "threads", name: "Threads and scheduling", group: "Client", description: "Client ownership and worker handoffs.", source: "../../docs/events.md", render() {
    return `<h1>Threads and scheduling</h1><p class="lead">Move work safely between workers and the client.</p>` +
    section("ownership", "Thread ownership", `<p>Initialization, ticks, keyboard input, HUD and screen access belong to the client thread. Packet callbacks run on the packet method's caller. Transformation callbacks run on the target method's caller.</p><p>${typeLink("ClientAccess")} checks the current thread before game access. Caching it during initialization does not permit later use on workers.</p>`) +
    section("scheduler", "Client scheduler", `<p>Cache <code>context.clientScheduler()</code> during initialization. ${typeLink("ClientScheduler")} accepts worker submissions through <code>execute(Runnable)</code> and <code>submit(Callable)</code>, returning a <code>CompletableFuture</code>.</p><p>Work always queues for a later client tick, including submissions made on the client. Never block the client waiting for that future.</p>`) +
    section("queue", "Queue behavior", `<p>The shared queue holds at most 1024 pending tasks. Overflow returns an exceptionally completed future with <code>RejectedExecutionException</code>. Tasks execute FIFO within a cooperative budget of 2 ms per client tick or 5 ms per server tick, with at least one task per tick; the rest wait in order. Nested submissions wait for the next tick. Configure the budget with <code>agility.clientTaskBudgetMillis</code> and <code>agility.serverTaskBudgetMillis</code>.</p><p>Cancellation before execution skips the work. Task exceptions complete the future exceptionally and leave later tasks running.</p>`) +
    section("contracts", "Thread contracts", `<p>${typeLink("CallbackThread")} describes callback execution. ${typeLink("ThreadConfined")} describes operation ownership. ${typeLink("ThreadGuard")} supports owner-thread checks in mod code.</p>`);
  }},
  { id: "ui", name: "Screens and HUD", group: "Client", description: "Smooth shapes, fonts, animation and custom screens.", source: "../../docs/ui.md", render() {
    return `<h1>Screens and HUD</h1><p class="lead">Draw anti-aliased shapes and TrueType text, animate them and handle input in custom screens.</p>` +
    section("canvas", "Canvas", `<p>${typeLink("Canvas")} draws in scaled GUI units and accepts fractions. Shapes are anti-aliased and snapped to real pixels. A Canvas is valid only during its render callback.</p>${code("Panel.java", 'canvas.shadow(x, y, 240, 120, 14, 18, 0x80000000);\ncanvas.rect(x, y, 240, 120, 14, 0xfa17181b);\ncanvas.outline(x + 16, y + 72, 120, 24, 12, 1, 0x40ffffff);\ncanvas.text(title, "Settings", x + 16, y + 14, Ui.TEXT);')}${table(["Method", "Draws"], [["<code>rect</code>", "Filled rectangle with smooth corners, one radius or one per corner"], ["<code>outline</code>", "Rounded outline inside the rectangle"], ["<code>circle</code>", "Filled circle"], ["<code>shadow</code>", "Soft shadow spreading past the edges"], ["<code>text(Font, ...)</code>", "TrueType text with kerning and subpixel positioning"], ["<code>picture</code>", "An uploaded picture"]])}<p>Masks and glyphs share one texture atlas, so a screen usually batches into a few draw calls.</p>`) +
    section("fonts", "Fonts", `<p><code>client.font(size)</code> returns the built-in Inter; <code>font(weight, size)</code> picks regular, medium, semibold or bold. <code>font(bytes, size)</code> loads a TrueType font from the mod JAR. ${typeLink("Font")} measures text with <code>width</code>, <code>ascent</code>, <code>lineHeight</code> and <code>fit</code>, and <code>sized</code> returns the same face at another size.</p>`) +
    section("state", "Canvas state", `<p><code>push</code> saves the translation, opacity and clip; <code>pop</code> restores them. <code>translate</code> moves everything drawn, <code>opacity</code> multiplies alpha and <code>clip</code> intersects the drawing area.</p>`) +
    section("animation", "Animation", `<p>${typeLink("Animation")} eases to a target over a duration and reads the clock, so it needs no update call. ${typeLink("Spring")} follows a moving target for drags and scrolling. ${typeLink("Easing")} provides curves including CSS <code>cubicBezier</code>, and ${typeLink("Colors")} blends colours.</p>${code("Hover.java", 'Animation hover = new Animation(0).duration(140);\nfloat t = hover.to(hovered ? 1 : 0).value();\ncanvas.rect(x, y, w, h, 8, Colors.mix(Ui.SURFACE, Ui.HOVER, t));')}<p>Start the game with <code>-Dagility.reducedMotion=true</code> to make animations jump to their targets.</p>`) +
    section("screens", "Custom screens", `<p>Implement ${typeLink("ClientScreen")} with a title and render method. Optional handlers cover layout on open and resize, mouse movement, clicks, drags, releases, scrolling, key presses and releases, typed characters and closure. <code>pausesGame</code> and <code>closesOnEscape</code> control pausing and Escape.</p><p>Use ${typeLink("ClientAccess")} to open or close a screen, check input state, read the cursor position and FPS.</p>`) +
    section("pictures", "Pictures", `<p>${typeLink("Bitmap")} is an immutable ARGB image with crop, scale and draw helpers. Get one from <code>readImage</code> with a file or bytes, or let the player choose a file with <code>pickImage</code>, which opens the system file picker and completes with empty when cancelled. It completes off the client thread. <code>readImage</code> is safe there, so decode the file first and hand the bitmap back through the client scheduler.</p><p>Upload a bitmap with <code>picture</code> and draw it with <code>Canvas.picture</code>, optionally from a source rectangle. Call <code>update</code> to replace its pixels and <code>close</code> when the screen no longer needs it.</p>`) +
    section("capes", "Capes", `<p><code>setCape</code> replaces the local player's cape with a bitmap in the standard 64x32 cape layout, or any multiple of it. Only this player sees it. <code>clearCape</code> restores the normal cape.</p>`) +
    section("hud", "HUD drawing", `<p>Register <code>onHud</code> during initialization. ${typeLink("HudCallback")} runs during GUI extraction after the vanilla HUD, while the HUD is visible and no screen is open.</p>`) +
    section("settings", "Settings", `<p><code>context.config()</code> returns the mod's ${typeLink("Config")}: typed values in a properties file, loaded once, shared and saved atomically on shutdown.</p>`) +
    section("widgets", "Widget helpers", `<p>${typeLink("Ui")} contains hit testing, buttons, animated toggles and shared colors. <a href="../../docs/ui.md">Read the UI guide</a> for the full toolkit.</p>`);
  }},
  { id: "server", name: "Dedicated servers", group: "Server", description: "Server mods, player events and commands.", source: "../../docs/server.md", render() {
    return `<h1>Dedicated servers</h1><p class="lead">Run native mods on the official Minecraft server.</p>` +
    section("run-server", "Run a server", `<p>Put <code>agility-server-0.4.0.jar</code> next to the official <code>server.jar</code> and start it instead. Server mods go in <code>agility/mods</code>.</p>${code("Terminal", "java -Xmx4G -jar agility-server-0.4.0.jar nogui")}<p>The launcher unpacks the server bundle with checksum verification, starts Agility in the same JVM and calls Minecraft's main class with your arguments.</p>`) +
    section("environment", "Mod environment", `<p>Set <code>environment</code> to <code>server</code>, <code>client</code> or <code>*</code>. Mods for the other side are skipped. ${typeLink("Environment")} reports the running side.</p>`) +
    section("server-api", "Server API", `${code("ServerMod.java", 'ServerAccess server = context.server();\ncontext.onPlayerJoin("greet", player -> server.message(player.id(), "Welcome, " + player.name()));\ncontext.registerCommand("spawn", 0, (source, arguments) -> source.reply("Spawn is at 0, 64, 0"));\ncontext.onServerStopping("flush", () -> saveData());')}${table(["Method", "Behavior"], [["<code>server()</code>", `${typeLink("ServerAccess")}: tick time, players, broadcast, messages, kicks and console commands`], ["<code>onPlayerJoin</code>", `After the player is placed in the world, with a ${typeLink("PlayerView")}`], ["<code>onPlayerLeave</code>", "Before the player is removed"], ["<code>onServerStopping</code>", "Before worlds are saved"], ["<code>registerCommand</code>", `A literal with optional free-text arguments and a permission level from 0 to 4; see ${typeLink("CommandCallback")}`], ["<code>serverScheduler()</code>", `${typeLink("ServerScheduler")} handoff to the next server tick`]])}`) +
    section("commands", "Commands", `<p>${typeLink("CommandSource")} replies to the sender and reports its player and permissions. A failing command reports the error, counts as a failure and stays registered. Commands cannot replace vanilla commands and survive <code>/reload</code>.</p>`) +
    section("server-hooks", "Server method hooks", `<p><code>resolveMethod("server.tick")</code> targets <code>MinecraftServer.tickServer</code>. Server JARs that reference Minecraft classes or targets are remapped with <code>remap_mod.py --server</code>, because the client and server are obfuscated differently.</p>`) +
    section("server-dev", "Development", `<p>Set <code>environment = 'server'</code> in the Gradle plugin and use <code>runServer</code> or <code>debugServer</code>. The repository's <a href="../../example-server-mod">example server mod</a> covers events, commands and a bootstrap hook.</p>`);
  }},
  { id: "bootstrap", name: "Startup hooks", group: "Transformations", description: "Method hooks, cancellation, modifiers and priorities.", source: "../../docs/developer-hooks.md", render() {
    return `<h1>Startup hooks</h1><p class="lead">Register transformations before game classes load.</p>` +
    section("bootstrap", "Bootstrap entrypoint", `<p>Implement ${typeLink("AgilityBootstrap")} and set <code>bootstrap</code> in the mod descriptor. Use ${typeLink("BootstrapContext")} to resolve aliases and register hooks. Do not load Minecraft classes during bootstrap.</p><p>The adapter supplies <code>client.tick</code> and <code>client.frame</code>. Other symbolic targets belong in the mod's mapping alias resource.</p>`) +
    section("methods", "Method hooks", `${table(["Operation", "Behavior"], [["<code>hook</code>", "Observe entry or normal returns."], ["<code>inject</code>", "Cancellable method-entry injection."], ["<code>modifyArgument</code>", "Replace an entry argument by index, excluding the receiver."], ["<code>modifyReturn</code>", "Replace each original normal return value."]])}<p>Cancellation skips the body and later hooks for that invocation. Return modifiers do not run on thrown exceptions or on an injected cancellation result.</p>`) +
    section("priorities", "Priorities", `<p>${typeLink("HookOrder")} executes higher integer priorities first. Ties preserve dependency and registration order. The default priority is 1000.</p>`) +
    section("validation", "Value validation", `<p>Primitive replacements use the exact boxed type. Reference replacements must be assignable. Invalid values or ordinary exceptions disable that callback and preserve normal execution for the invocation.</p>`) +
    section("members", "Private member access", `<p><code>accessor</code> and <code>invoker</code> create lazy wrappers without loading game classes during bootstrap. Static members use a null receiver. Final fields cannot be written, and invokers propagate target exceptions.</p><p>See ${typeLink("FieldAccessor")}, ${typeLink("MethodInvoker")}, ${typeLink("TypedFieldAccessor")} and ${typeLink("TypedMethodInvoker")}.</p>`);
  }},
  { id: "instructions", name: "Instruction targets", group: "Transformations", description: "Selectors, ordinals, local capture and redirects.", source: "../../docs/developer-hooks.md", render() {
    return `<h1>Instruction targets</h1><p class="lead">Select operations inside an exact target method.</p>` +
    section("selectors", "Selectors", `<p>${typeLink("InjectionSite")} matches original bytecode before Agility transforms it.</p>${table(["Selector", "Matches"], [["<code>head()</code>", "Method entry."], ["<code>returns()</code>", "Every original normal return."], ["<code>tail()</code>", "Last normal return in bytecode order. Early returns bypass it."], ["<code>invoke(method)</code>", "Exact ordinary method call."], ["<code>field(field, operation)</code>", "Exact field read or write."], ["<code>constant(value)</code>", "Null, Integer, Long, Float, Double or String literal."]])}`) +
    section("ordinals", "Ordinals and shifts", `<p>The default ordinal of <code>-1</code> selects every match. <code>ordinal(0)</code> selects the first instruction. Ordinals count instructions, not runtime executions.</p><p><code>after()</code> observes a completed INVOKE, FIELD or CONSTANT operation. HEAD, RETURN and TAIL support BEFORE only. Missing selectors and ordinals fail startup.</p>`) +
    section("capture", "Local capture", `<p><code>capture</code> selects initialized locals using ${typeLink("LocalCapture")} JVM slots and descriptors. ${typeLink("InstructionContext")} reads those values and can update them with <code>setLocal</code>.</p><p>Slot zero is the receiver in instance methods. Long and double consume two slots. Invalid, uninitialized or unreachable capture layouts fail preflight.</p><p>Updates write back before the method resumes; callback failures discard changes. Values already on the operand stack are unchanged.</p>`) +
    section("redirects", "Redirects", `<p><code>redirect</code> replaces an ordinary method call or field operation. ${typeLink("RedirectContext")} exposes the operation's receiver and arguments. Void operations return null; primitive results require the matching boxed type.</p><p>A successful redirect skips the original operation. A failed callback disables the redirect and executes the original instruction. Overlapping redirects fail preflight. There is no automatic proceed chain.</p><div class="notice"><strong>Supported instructions</strong><p>Static, virtual and interface calls, plus static and instance field reads and writes. Constructor calls, super calls, invokedynamic and operand-stack capture are unsupported.</p></div>`) +
    section("tests", "Executable examples", `<p>The repository's <a href="../../loader/src/test/java/dev/agility/loader/InstructionTest.java">instruction tests</a> cover selectors, wide locals, writeback, redirects and failures using explicit test fixtures.</p>`);
  }},
  { id: "tooling", name: "Mappings and tooling", group: "Development", description: "Readable targets, remapping and local debugging.", source: "../../gradle-plugin/README.md", render() {
    return `<h1>Mappings and tooling</h1><p class="lead">Compile with readable game names and remap for the runtime.</p>` +
    section("mappings", "Named mappings", `<p>The development workspace uses pinned official Minecraft mappings. Put symbolic targets in <code>agility.targets.properties</code> and resolve them during bootstrap. The remapper rewrites target aliases along with class, member and descriptor references.</p><p>Arbitrary string literals and reflection names are not remapped.</p>`) +
    section("gradle", "Gradle plugin", `<p>The local <code>dev.agility.mod</code> plugin prepares the game workspace, generates a descriptor and remaps the mod JAR.</p>${table(["Task", "Purpose"], [["<code>prepareAgility</code>", "Prepare the compile workspace."], ["<code>generateAgilityDescriptor</code>", "Generate native mod metadata."], ["<code>remapAgilityJar</code>", "Produce the runtime JAR."], ["<code>runClient</code>", "Build the mod and launch a separate development client."], ["<code>debugClient</code>", "Launch with a local JVM debugger."]])}`) +
    section("debug", "Debugging", `<p><code>debugClient</code> binds JDWP to <code>127.0.0.1:5005</code> and waits for attachment by default. The development game directory remains outside Gradle's build directory.</p><p>Read the <a href="../../gradle-plugin/README.md">plugin documentation</a> for configuration and current desktop validation limits.</p>`);
  }},
  { id: "compatibility", name: "Compatibility", group: "Development", description: "Version policy and supported environments.", source: "../../docs/api-stability.md", render() {
    return `<h1>Compatibility</h1><p class="lead">The public contract and its current limits.</p>` +
    section("scope", "Runtime support", `<p>The shipped adapters target Minecraft 1.21 to 1.21.11 (Java 21) and 26.1 to 26.3 (Java 25) on the client and the dedicated server. One loader JAR serves all of them and detects the version at startup. Another Minecraft version requires its own tested adapters and bridges. Singleplayer's integrated server does not run server mods yet.</p>`) +
    section("api", "Public API", `<p>The mod API is <code>dev.agility.api</code>. Loader implementations, bridge internals, bundled ASM and build tools are not public mod APIs.</p><p><code>api=1</code> identifies the entrypoint contract. Optional features still require a host that implements them.</p>`) +
    section("license", "License", `<p>Agility is licensed under the <a href="../../LICENSE">Apache License, Version 2.0</a>. Use it, fork it and ship it, including in closed-source mods. Keep <code>LICENSE</code> and <code>NOTICE</code> with redistributions.</p>`) +
    section("versions", "Version policy", `<p>Patch releases in the 0.1 line preserve the committed public descriptors, declarations and constants. Additive default methods and new types are permitted. Breaking releases before 1.0 require a minor version change, a new contract and a migration note.</p><p>The direct build checks the committed API baseline. Signature checks do not establish behavioral or concurrency compatibility.</p>`);
  }},
  { id: "performance", name: "Profiling", group: "Development", description: "Callback timing, cost and benchmark scope.", source: "../../docs/performance-costs.md", render() {
    return `<h1>Profiling</h1><p class="lead">Measure callback work before changing its frequency.</p>` +
    section("reports", "Callback reports", `<p>On normal shutdown, Agility writes <code>profile.json</code> into the instance's Agility directory. Reports include invocation and failure counts, sample count, mean sampled duration and maximum sampled duration. Method hooks report the owning mod, target, injection point, calls, sampled mean, maximum, p95 and p99, estimated total time and failures. <code>taskQueue</code> reports scheduler depth, deferrals and budget overruns.</p>`) +
    section("sampling", "Sampling", `<p>The default profiles one in every 64 invocations of each callback, including its first invocation. Use <code>-Dagility.profileEvery=1</code> to time every invocation or <code>-Dagility.profileEvery=0</code> to retain counts without timing.</p><p>Sampling can miss spikes. First-use work and JIT compilation can distort small samples. Callback wall time does not measure total mod CPU, GPU, allocation or power consumption.</p>`) +
    section("costs", "Transformation cost", `<p>Instruction capture and redirects allocate boxed operands and context objects. Use lightweight Runnable observers when captured state is unnecessary, and keep expensive work out of per-frame hooks.</p>`) +
    section("benchmarks", "Benchmark scope", `<p>There are no recorded in-game FPS or power improvements, or completed Fabric comparison results. The repository includes a <a href="../../docs/benchmarking.md">startup and memory benchmark harness</a> for controlled comparisons.</p>`);
  }}
];
const navigation = document.querySelector("#navigation");
const article = document.querySelector("#article");
const outline = document.querySelector("#outline");
const types = new Map(AGILITY_REFERENCE.map(entry => [entry.name, entry]));
const aliases = { overview: "getting-started", "first-mod": "getting-started", sites: "instructions", capture: "instructions~capture", redirects: "instructions~redirects", access: "bootstrap~members", types: "type:ModContext" };

function renderNavigation() {
  navigation.replaceChildren();
  const entries = mode === "guides" ? guides : AGILITY_REFERENCE;
  for (const group of [...new Set(entries.map(entry => entry.group))]) {
    const block = document.createElement("div");
    block.className = "nav-group";
    const heading = document.createElement("p");
    heading.textContent = group;
    block.append(heading);
    for (const entry of entries.filter(entry => entry.group === group)) {
      const id = mode === "guides" ? entry.id : `type:${entry.name}`;
      const link = document.createElement("a");
      link.href = `#${id}`;
      link.textContent = entry.name;
      link.className = id === currentPage ? "current" : "";
      if (id === currentPage) link.setAttribute("aria-current", "page");
      block.append(link);
    }
    navigation.append(block);
  }
  document.querySelectorAll("[data-mode]").forEach(button => button.setAttribute("aria-pressed", String(button.dataset.mode === mode)));
}

function setNavigation(open) {
  document.body.classList.toggle("navigation-open", open);
  document.querySelector(".menu-toggle").setAttribute("aria-expanded", String(open));
  document.querySelector(".navigation-backdrop").hidden = !open;
}

function renderType(entry) {
  const safeName = escapeHtml(entry.name);
  const memberSections = entry.members.map((member, index) => `<section class="member" id="member-${index}"><div class="member-heading"><h3>${escapeHtml(member.name)}</h3><a href="${escapeHtml(entry.reference)}#${escapeHtml(member.id)}" aria-label="Java reference for ${escapeHtml(member.name)}">Java reference</a></div><pre class="member-signature"><code>${escapeHtml(member.signature)}</code></pre>${member.description ? `<p>${escapeHtml(member.description)}</p>` : ""}</section>`).join("");
  article.innerHTML = `<div class="type-label">${escapeHtml(entry.kind)}</div><h1 class="type-title">${safeName}</h1>${entry.description ? `<p class="lead">${escapeHtml(entry.description)}</p>` : ""}<p class="package-name">${escapeHtml(entry.package)}</p>${code("Declaration", entry.declaration)}<section class="article-section" id="members"><h2>Members</h2><div class="member-filter"><label for="member-filter">Filter members</label><input id="member-filter" type="search" placeholder="Find a method or field" autocomplete="off"></div><div id="members-list">${memberSections || '<p class="subtle">This type has no declared members.</p>'}</div><p id="no-members" hidden>No matching members.</p></section>`;
  const filter = document.querySelector("#member-filter");
  filter.addEventListener("input", () => {
    let matches = 0;
    const query = filter.value.trim().toLowerCase();
    document.querySelectorAll(".member").forEach((element, index) => {
      const member = entry.members[index];
      element.hidden = !`${member.name} ${member.signature} ${member.description}`.toLowerCase().includes(query);
      if (!element.hidden) matches++;
    });
    document.querySelector("#no-members").hidden = matches !== 0;
  });
}

function updateOutline(type) {
  outline.replaceChildren();
  if (outlineObserver) outlineObserver.disconnect();
  const headings = [...article.querySelectorAll(type ? ".member" : ".article-section")];
  const links = [];
  const seen = new Set();
  for (const heading of headings) {
    const label = heading.querySelector(type ? "h3" : "h2").textContent;
    if (seen.has(label)) continue;
    seen.add(label);
    const link = document.createElement("a");
    link.href = `#${currentPage}~${heading.id}`;
    link.textContent = label;
    link.dataset.target = heading.id;
    links.push(link);
    outline.append(link);
  }
  outlineObserver = new IntersectionObserver(entries => {
    for (const entry of entries) {
      if (!entry.isIntersecting) continue;
      for (const link of links) link.classList.toggle("current", link.dataset.target === entry.target.id);
    }
  }, { rootMargin: "-80px 0px -60% 0px" });
  headings.forEach(heading => outlineObserver.observe(heading));
}

function renderRoute() {
  let [route, target] = decodeURIComponent(location.hash.slice(1)).split("~");
  route = aliases[route] || route || "getting-started";
  if (route.includes("~")) [route, target] = route.split("~");
  const type = route.startsWith("type:") ? types.get(route.slice(5)) : null;
  const guide = guides.find(entry => entry.id === route);
  if (!type && !guide) {
    location.replace("#getting-started");
    return;
  }
  const changed = currentPage !== route || !article.children.length;
  currentPage = route;
  if (changed) {
    mode = type ? "api" : "guides";
    renderNavigation();
    if (type) renderType(type);
    else article.innerHTML = guide.render();
    document.querySelector("#breadcrumb").textContent = type ? `API reference   ${type.group}` : guide.group;
    document.title = `${type ? type.name : guide.name} | Agility`;
    document.querySelector("#page-source").href = type ? type.source : guide.source;
    const pages = type ? AGILITY_REFERENCE : guides;
    const index = pages.indexOf(type || guide);
    document.querySelector("#page-navigation").innerHTML = [pages[index - 1], pages[index + 1]].map((entry, offset) => entry ? `<a class="${offset ? "next-page" : "previous-page"}" href="#${type ? `type:${entry.name}` : entry.id}"><span>${offset ? "Next" : "Previous"}</span><strong>${escapeHtml(entry.name)}</strong>${arrow}</a>` : '<span></span>').join("");
    updateOutline(Boolean(type));
    document.querySelector("#member-filter")?.setAttribute("aria-label", "Filter members");
    window.scrollTo({ top: 0, behavior: "instant" });
    navigation.querySelector(".current")?.scrollIntoView({ block: "nearest" });
  }
  if (target) requestAnimationFrame(() => document.getElementById(target)?.scrollIntoView({ block: "start" }));
  setNavigation(false);
}

for (const button of document.querySelectorAll("[data-mode]")) {
  button.addEventListener("click", () => {
    mode = button.dataset.mode;
    renderNavigation();
  });
}
document.querySelector(".menu-toggle").addEventListener("click", () => setNavigation(!document.body.classList.contains("navigation-open")));
document.querySelector(".navigation-backdrop").addEventListener("click", () => setNavigation(false));
navigation.addEventListener("click", event => {
  if (event.target.closest("a")) setNavigation(false);
});
window.addEventListener("hashchange", renderRoute);

article.addEventListener("click", async event => {
  const button = event.target.closest(".copy-code");
  if (!button) return;
  const text = button.closest(".code-block").querySelector("code").textContent;
  try {
    await navigator.clipboard.writeText(text);
    button.textContent = "Copied";
  } catch {
    const range = document.createRange();
    range.selectNodeContents(button.closest(".code-block").querySelector("code"));
    const selection = window.getSelection();
    selection.removeAllRanges();
    selection.addRange(range);
    button.textContent = "Select and copy";
  }
  setTimeout(() => button.textContent = "Copy", 1800);
});

const searchDialog = document.querySelector(".search-dialog");
const searchInput = document.querySelector("#search");
const searchResults = document.querySelector("#search-results");
const searchEntries = [
  ...guides.map(entry => ({ label: entry.name, description: entry.description, group: "Guide", href: `#${entry.id}` })),
  ...AGILITY_REFERENCE.flatMap(entry => [
    { label: entry.name, description: entry.description || entry.package, group: entry.kind, href: `#type:${entry.name}` },
    ...entry.members.map((member, index) => ({ label: `${entry.name}.${member.name}`, description: member.signature, group: "Member", href: `#type:${entry.name}~member-${index}` }))
  ])
];
let searchSelection = 0;
function highlightSearchSelection() {
  [...searchResults.querySelectorAll("a")].forEach((link, index) => {
    link.classList.toggle("selected", index === searchSelection);
    if (index === searchSelection) link.scrollIntoView({ block: "nearest" });
  });
}
function updateSearch() {
  const query = searchInput.value.trim().toLowerCase();
  const results = query ? searchEntries.filter(entry => `${entry.label} ${entry.description}`.toLowerCase().includes(query)).sort((a, b) => Number(b.label.toLowerCase().startsWith(query)) - Number(a.label.toLowerCase().startsWith(query))).slice(0, 35) : searchEntries.filter(entry => entry.group === "Guide").slice(0, 7);
  searchResults.innerHTML = results.length ? `<p class="search-results-label">${query ? "Results" : "Guides"}</p>` + results.map(entry => `<a href="${escapeHtml(entry.href)}"><div><strong>${escapeHtml(entry.label)}</strong><span>${escapeHtml(entry.description)}</span></div><span class="result-kind">${escapeHtml(entry.group)}</span></a>`).join("") : '<p class="search-empty">No matches. Try a type or method name.</p>';
  searchSelection = 0;
  highlightSearchSelection();
}
function openSearch() {
  if (!searchDialog.open) searchDialog.showModal();
  searchInput.value = "";
  updateSearch();
  searchInput.focus();
}
document.querySelector(".search-trigger").addEventListener("click", openSearch);
document.querySelector(".close-search").addEventListener("click", () => searchDialog.close());
searchInput.addEventListener("input", updateSearch);
searchInput.addEventListener("keydown", event => {
  const count = searchResults.querySelectorAll("a").length;
  if ((event.key === "ArrowDown" || event.key === "ArrowUp") && count) {
    event.preventDefault();
    searchSelection = (searchSelection + (event.key === "ArrowDown" ? 1 : -1) + count) % count;
    highlightSearchSelection();
  }
  if (event.key === "Enter") {
    event.preventDefault();
    searchResults.querySelectorAll("a")[searchSelection]?.click();
  }
});
searchResults.addEventListener("click", event => {
  if (event.target.closest("a")) searchDialog.close();
});
searchDialog.addEventListener("click", event => {
  if (event.target === searchDialog) {
    const bounds = searchDialog.getBoundingClientRect();
    if (event.clientY < bounds.top || event.clientY > bounds.bottom || event.clientX < bounds.left || event.clientX > bounds.right) searchDialog.close();
  }
});
document.addEventListener("keydown", event => {
  if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === "k") {
    event.preventDefault();
    openSearch();
  }
  if (event.key === "Escape") setNavigation(false);
});
if (/Mac|iPhone|iPad/.test(navigator.platform)) document.querySelector(".search-trigger kbd").textContent = "⌘ K";
renderRoute();
