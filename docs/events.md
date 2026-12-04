# Packet and rendering events

Register listeners during normal `AgilityMod.onInitialize`. Every listener has a unique name within the mod and returns a cancellable subscription. Exceptions disable only the failing listener. These callbacks appear in `profile.json` as `packet`, `world-render` and `entity-render`, with thread-safe counts and sampled timings.

```java
context.onPacket("observe-packets", event -> {
    // event.connection(), event.packet(): native objects
    // event.outbound(): true for send, false for receive
    return false; // true cancels this operation and stops later listeners
});
context.onWorldRender("world-frame", event -> {
    // Before LevelRenderer.renderLevel. event.renderer(), event.camera().
});
context.onEntityRender("entity-submit", event -> {
    // Before EntityRenderDispatcher.submit, with renderState/cameraState,
    // relative x/y/z, poseStack and the node collector.
});
```

On the client, packet events apply only to client-side connections (`getReceiving() == CLIENTBOUND`), including the client end of an integrated-server connection. On a dedicated server they apply to every player connection. Receive events run at the entry of the typed `Connection.channelRead0` method on the network/event-loop thread. Outbound events run before the three-argument `send` method queues work, on its caller's thread. They may execute concurrently. They are not client-thread gameplay events: do not access the world/UI from a network callback. Handle only the packet work required and return promptly.

Cancelling receive skips that handler; cancelling send skips queueing and does not invoke the supplied completion listener. Cancellation deliberately prevents normal packet processing; mods must maintain the protocol behavior they require. Cancellation does not modify the packet. Use explicit method argument injection if packet replacement is needed.

World and entity events run on the render thread at method entry. The entity object is a **render state**, not a live game entity, from 1.21.5 on. On 1.21 to 1.21.4 it is the `Entity` passed to `EntityRenderDispatcher.render`. Before 1.21.9 `cameraState` is null and `collector` is a `MultiBufferSource`. Minecraft 1.21.9 and later use render extraction/submission; these are not after-GPU-render hooks. There is no after-render phase or high-level 3D Canvas yet. Draw through compatible game rendering APIs when needed, using named compilation/remapping. The event fields use `Object` so API-only mods do not require Minecraft classes; native types require the development workspace.

Listener lists use immutable snapshots. Registration belongs on the client thread; event subscriptions may be closed safely from another thread. Already-running callbacks can complete after cancellation. Event objects are created only when that event has listeners; no event object is created on the no-listener path. Active callbacks run with their mod's thread context class loader and restore the caller's context afterward.

These hooks pass bytecode/JVM linkage verification and concurrency tests. Network traffic and actual world/entity drawing still need an interactive game session.

## Thread contracts

`@CallbackThread` annotations on `ModContext` and bootstrap methods describe callback execution for IDEs/reflection tools. `@ThreadConfined` describes API operations separately: client access belongs to the client thread, and bootstrap registration belongs to the startup thread.

| API/callback | Execution thread | Enforcement |
| --- | --- | --- |
| Mod initialization, tick, frame, keyboard, world presence | Minecraft client thread | Engine owner checks |
| HUD, world render entry, entity submit entry | Render thread, the same client thread on 1.21.x | Engine/render dispatch checks |
| Inbound packet | Typed network method's caller, normally Netty event loop | Thread-safe listener snapshots/counters; no automatic handoff |
| Outbound packet | Sending method's caller; may be the client or a worker | Thread-safe listener snapshots/counters; no automatic handoff |
| Developer injection/modifier | Target method's caller | Recorded API contract; target determines concurrency |
| Bootstrap registration | Startup thread before game loading | Hook registry owner/freeze checks |
| ClientAccess calls | Minecraft client thread | Every bridge method checks the actual Minecraft thread |
| Server initialization, ticks, player events, stopping, commands | Minecraft server thread | Engine owner checks |
| ServerAccess calls | Minecraft server thread | Every bridge method checks the actual server thread |

Caching `ClientAccess` during initialization does not permit using it later on a packet/worker thread. That access throws before touching game input/UI/state. World/entity dispatch on another thread is also rejected before listeners run. These checks do not turn arbitrary native Minecraft objects into thread-safe values, and no implicit executor queues work to another thread. `ThreadGuard` is available for mods that need their own owner-thread checks.

## Moving work to the client

On a dedicated server use `context.serverScheduler()` instead; it has the same queue, limits and semantics and runs work at the next server tick. Server events and commands are described in [dedicated servers](server.md).

Cache `context.clientScheduler()` during initialization. Its `execute(Runnable)` and `submit(Callable<T>)` methods may be called from network/worker threads and return `CompletableFuture`s. Work always queues for a later client tick entry, even when submitted from the client itself.

```java
var client = context.clientScheduler();
context.onPacket("inspect", event -> {
    // When a particular packet requires a UI/state update:
    // client.execute(() -> applyPendingUpdate());
    return false;
});
```

Use immutable data when passing work across threads. Do not retain a packet/event object unless its native API permits that. Scheduled work executes with the submitting mod's class-loader scope and restores the previous context afterward. Exceptions complete that task's future exceptionally; later tasks continue. JVM errors remain fatal. CompletableFuture continuations follow Java's usual execution rules; use this scheduler explicitly for subsequent client work.

The shared queue holds at most 1024 pending tasks; overflow returns an exceptionally completed future with `RejectedExecutionException`. Tasks run FIFO under a cooperative time budget: 2 ms per tick on the client and 5 ms on a dedicated server. At least one task runs every tick; once the budget is spent the remaining tasks wait, in order, for the next tick. Set `-Dagility.clientTaskBudgetMillis` or `-Dagility.serverTaskBudgetMillis` to change it, or `0` to run every waiting task each tick. The budget cannot interrupt a task: one task that takes 100 ms still blocks the game thread for 100 ms. A nested submission waits until the next tick, preventing recursive drain loops. Cancellation before execution skips the callback, without interrupting running client work. Do not block the client thread on a queued future, and keep each submitted callback short. Empty queue dispatch performs no allocation and reads no clock. `profile.json` reports the queue under `taskQueue`: budget, current and maximum depth, submitted, executed, deferred and rejected tasks, budget overruns and execution time.
