package dev.agility.loader;

import dev.agility.api.Config;
import dev.agility.api.ModContext;
import dev.agility.api.Subscription;
import dev.agility.api.TickCallback;
import dev.agility.api.ClientAccess;
import dev.agility.api.KeyCallback;
import dev.agility.api.ModInfo;
import dev.agility.api.WorldCallback;
import dev.agility.api.CommandCallback;
import dev.agility.api.CommandSource;
import dev.agility.api.Environment;
import dev.agility.api.PlayerCallback;
import dev.agility.api.PlayerView;
import dev.agility.api.ServerAccess;
import dev.agility.api.thread.ServerScheduler;
import dev.agility.api.event.EventCallback;
import dev.agility.api.event.PacketCallback;
import dev.agility.api.event.WorldRenderEvent;
import dev.agility.api.event.EntityRenderEvent;
import dev.agility.api.ui.Canvas;
import dev.agility.api.ui.HudCallback;
import java.nio.file.Path;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

final class Engine {
    private final Thread owner = Thread.currentThread();
    private final int sampleEvery;
    private final ClientAccess client;
    private final ServerBridge server;
    private final Path configuration;
    private final List<ModInfo> mods;
    final EventHub events;
    private final ClientTasks clientTasks;
    private final PriorityQueue<TickTask> scheduled = new PriorityQueue<>(
            Comparator.comparingLong((TickTask task) -> task.due).thenComparingLong(task -> task.order));
    private final List<CallbackMetric> metrics = new ArrayList<>();
    private final Set<String> names = new HashSet<>();
    private final Map<String, ClassLoader> scopes = new HashMap<>();
    private FrameTask[] frames = new FrameTask[0];
    private HudTask[] hud = new HudTask[0];
    private KeyTask[] keys = new KeyTask[0];
    private WorldTask[] worlds = new WorldTask[0];
    private PlayerTask[] joins = new PlayerTask[0];
    private PlayerTask[] leaves = new PlayerTask[0];
    private StopTask[] stops = new StopTask[0];
    private final List<CommandTask> commands = new CopyOnWriteArrayList<>();
    private boolean inWorld;
    private long tick;
    private long frame;
    private long sequence;

    Engine(int sampleEvery) {
        this(sampleEvery, null, Path.of("."));
    }

    Engine(int sampleEvery, ClientAccess client, Path configuration) {
        this(sampleEvery, client, configuration, List.of());
    }

    Engine(int sampleEvery, ClientAccess client, Path configuration, List<ModInfo> mods) {
        this(sampleEvery, client, null, configuration, mods);
    }

    Engine(int sampleEvery, ServerBridge server, Path configuration, List<ModInfo> mods) {
        this(sampleEvery, null, Objects.requireNonNull(server, "server"), configuration, mods);
    }

    private Engine(int sampleEvery, ClientAccess client, ServerBridge server, Path configuration, List<ModInfo> mods) {
        if (sampleEvery < 0) { throw new IllegalArgumentException("profileEvery must be >= 0"); }
        this.sampleEvery = sampleEvery;
        this.client = client;
        this.server = server;
        this.clientTasks = new ClientTasks(budget(server == null ? "agility.clientTaskBudgetMillis" : "agility.serverTaskBudgetMillis",
                server == null ? 2 : 5));
        this.configuration = configuration;
        this.mods = List.copyOf(mods);
        this.events = new EventHub(sampleEvery);
    }

    private final Map<String, Config> configs = new java.util.concurrent.ConcurrentHashMap<>();

    void saveConfigs() {
        configs.forEach((mod, config) -> {
            try { config.save(); }
            catch (java.io.IOException | RuntimeException exception) {
                System.err.println("[Agility] Cannot save settings for " + mod + ": " + exception.getMessage());
            }
        });
    }

    ModContext context(String modId) {
        assertThread();
        dev.agility.api.thread.ClientScheduler clientScheduler = clientTasks.scoped(scopes.get(modId));
        ServerScheduler serverScheduler = clientTasks.serverScoped(scopes.get(modId));
        return new ModContext() {
            @Override public String modId() { return modId; }
            @Override public Environment environment() { return server == null ? Environment.CLIENT : Environment.SERVER; }
            @Override public dev.agility.api.thread.ClientScheduler clientScheduler() {
                if (server != null) { throw new UnsupportedOperationException("Use serverScheduler() on a dedicated server"); }
                return clientScheduler;
            }
            @Override public ServerScheduler serverScheduler() {
                if (server == null) { throw new UnsupportedOperationException("Server scheduling is only available on a dedicated server"); }
                return serverScheduler;
            }
            @Override public ServerAccess server() {
                assertThread();
                if (server == null) { throw new UnsupportedOperationException("Server access is only available on a dedicated server"); }
                return server;
            }
            @Override public Subscription onPlayerJoin(String name, PlayerCallback callback) {
                return registerPlayer(modId, name, callback, true);
            }
            @Override public Subscription onPlayerLeave(String name, PlayerCallback callback) {
                return registerPlayer(modId, name, callback, false);
            }
            @Override public Subscription onServerStopping(String name, Runnable callback) {
                return registerStop(modId, name, callback);
            }
            @Override public Subscription registerCommand(String name, int permissionLevel, CommandCallback callback) {
                return Engine.this.registerCommand(modId, name, permissionLevel, callback);
            }

            @Override public Subscription everyTicks(String name, int intervalTicks, TickCallback callback) {
                return registerTick(modId, name, intervalTicks, callback);
            }

            @Override public Subscription afterFrame(String name, Runnable callback) {
                requireClient("Frame callbacks");
                return registerFrame(modId, name, callback);
            }

            @Override public Subscription onHud(String name, HudCallback callback) {
                requireClient("HUD callbacks");
                return registerHud(modId, name, callback);
            }

            @Override public Subscription onKey(String name, KeyCallback callback) {
                requireClient("Key callbacks");
                return registerKey(modId, name, callback);
            }

            @Override public ClientAccess client() {
                assertThread();
                if (server != null) { throw new UnsupportedOperationException("Client access is unavailable on a dedicated server"); }
                if (client == null) { throw new IllegalStateException("The Minecraft client bridge is not available"); }
                return client;
            }

            @Override public Path configDirectory() { return configuration.resolve(modId); }

            @Override public Config config() { return configs.computeIfAbsent(modId, id -> ModContext.super.config()); }

            @Override public List<ModInfo> mods() { return mods; }

            @Override public Subscription onWorldChange(String name, WorldCallback callback) {
                requireClient("World events");
                return registerWorld(modId, name, callback);
            }
            @Override public Subscription onPacket(String name, PacketCallback callback) {
                Objects.requireNonNull(callback); reserve(modId, name);
                return events.packets.register(modId, name, scopes.get(modId), callback::onPacket);
            }
            @Override public Subscription onWorldRender(String name, EventCallback<WorldRenderEvent> callback) {
                requireClient("World rendering events");
                Objects.requireNonNull(callback); reserve(modId, name);
                return events.worlds.register(modId, name, scopes.get(modId), event -> { callback.onEvent(event); return false; });
            }
            @Override public Subscription onEntityRender(String name, EventCallback<EntityRenderEvent> callback) {
                requireClient("Entity rendering events");
                Objects.requireNonNull(callback); reserve(modId, name);
                return events.entities.register(modId, name, scopes.get(modId), event -> { callback.onEvent(event); return false; });
            }
        };
    }

    private static long budget(String property, long fallbackMillis) {
        String value = System.getProperty(property);
        try {
            double millis = value == null ? fallbackMillis : Double.parseDouble(value);
            if (!(millis >= 0) || Double.isInfinite(millis)) { throw new NumberFormatException(value); }
            return (long) (millis * 1_000_000);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(property + " must be a number of milliseconds >= 0", exception);
        }
    }

    ClientTasks.Stats taskStats() { return clientTasks.stats(); }

    private void requireClient(String feature) {
        if (server != null) { throw new UnsupportedOperationException(feature + " are unavailable on a dedicated server"); }
    }

    ModContext context(String modId, ClassLoader loader) {
        assertThread();
        ClassLoader previous = scopes.putIfAbsent(modId, Objects.requireNonNull(loader, "loader"));
        if (previous != null && previous != loader) { throw new IllegalArgumentException("Mod scope already exists: " + modId); }
        return context(modId);
    }

    private synchronized Subscription registerTick(String mod, String name, int interval, TickCallback callback) {
        assertThread();
        if (interval < 1) { throw new IllegalArgumentException("intervalTicks must be >= 1"); }
        Objects.requireNonNull(callback, "callback");
        CallbackMetric metric = metric(mod, name, "tick", interval);
        TickTask task = new TickTask(metric, callback, tick + interval, sequence++);
        scheduled.add(task);
        return task;
    }

    private synchronized Subscription registerFrame(String mod, String name, Runnable callback) {
        assertThread();
        Objects.requireNonNull(callback, "callback");
        FrameTask task = new FrameTask(metric(mod, name, "frame", 1), callback);
        FrameTask[] updated = java.util.Arrays.copyOf(frames, frames.length + 1);
        updated[frames.length] = task;
        frames = updated;
        return task;
    }

    private CallbackMetric metric(String mod, String name, String kind, int interval) {
        reserve(mod, name);
        CallbackMetric metric = new CallbackMetric(mod, name, kind, interval, sampleEvery);
        metrics.add(metric);
        return metric;
    }

    private void reserve(String mod, String name) {
        assertThread();
        if (name == null || name.isBlank()) { throw new IllegalArgumentException("Callback name is required"); }
        if (!names.add(mod + "/" + name)) {
            throw new IllegalArgumentException("Duplicate callback: " + mod + "/" + name);
        }
    }

    private synchronized Subscription registerHud(String mod, String name, HudCallback callback) {
        assertThread();
        Objects.requireNonNull(callback, "callback");
        HudTask task = new HudTask(metric(mod, name, "hud", 1), callback);
        hud = java.util.Arrays.copyOf(hud, hud.length + 1);
        hud[hud.length - 1] = task;
        return task;
    }

    private synchronized Subscription registerKey(String mod, String name, KeyCallback callback) {
        assertThread();
        Objects.requireNonNull(callback, "callback");
        KeyTask task = new KeyTask(metric(mod, name, "key", 1), callback);
        keys = java.util.Arrays.copyOf(keys, keys.length + 1);
        keys[keys.length - 1] = task;
        return task;
    }

    synchronized void hud(Canvas canvas) {
        assertThread();
        for (HudTask task : hud) {
            if (task.metric.active) {
                task.canvas = canvas;
                try { task.invoke(); }
                finally { task.canvas = null; }
            }
        }
    }

    synchronized boolean key(int key, int scancode, int action, int modifiers) {
        assertThread();
        for (KeyTask task : keys) {
            if (task.metric.active) {
                task.key = key;
                task.scancode = scancode;
                task.action = action;
                task.modifiers = modifiers;
                task.consumed = false;
                task.invoke();
                if (task.consumed) { return true; }
            }
        }
        return false;
    }

    synchronized void tick() {
        assertThread();
        clientTasks.drain();
        tick++;
        boolean present = client != null && client.inWorld();
        if (present != inWorld) {
            inWorld = present;
            for (WorldTask task : worlds) {
                if (task.metric.active) { task.present = present; task.invoke(); }
            }
        }
        while (!scheduled.isEmpty() && scheduled.peek().due <= tick) {
            TickTask task = scheduled.remove();
            if (task.metric.active) {
                task.invoke();
                if (task.metric.active) {
                    task.due = tick + task.metric.interval;
                    scheduled.add(task);
                }
            }
        }
    }

    synchronized void frame() {
        assertThread();
        frame++;
        FrameTask[] snapshot = frames;
        for (FrameTask task : snapshot) {
            if (task.metric.active) { task.invoke(); }
        }
    }

    synchronized void playerJoined(PlayerView player) {
        assertThread();
        for (PlayerTask task : joins) {
            if (task.metric.active) {
                task.player = player;
                try { task.invoke(); }
                finally { task.player = null; }
            }
        }
    }

    synchronized void playerLeaving(PlayerView player) {
        assertThread();
        for (PlayerTask task : leaves) {
            if (task.metric.active) {
                task.player = player;
                try { task.invoke(); }
                finally { task.player = null; }
            }
        }
    }

    synchronized void stopping() {
        assertThread();
        for (StopTask task : stops) {
            if (task.metric.active) { task.invoke(); }
        }
    }

    List<ServerCommand> commands() { return List.copyOf(commands); }

    synchronized String report() { return report(List.of()); }

    synchronized String report(List<HookRegistry.HookProfile> hooks) {
        List<CallbackMetric> snapshot = new ArrayList<>(metrics);
        snapshot.addAll(events.metrics());
        return ProfileReport.render(tick, frame, sampleEvery, snapshot, clientTasks.stats(), hooks);
    }

    private void assertThread() {
        if (Thread.currentThread() != owner) {
            throw new IllegalStateException("Agility callbacks must be registered, dispatched and cancelled on the game thread");
        }
    }

    private abstract class Task implements Subscription {
        final CallbackMetric metric;
        private final ClassLoader scope;

        Task(CallbackMetric metric) { this.metric = metric; this.scope = scopes.get(metric.mod); }

        abstract void run() throws Exception;

        boolean disableOnFailure(Throwable failure) { return true; }

        final void invoke() {
            boolean sampled = metric.begin();
            long started = sampled ? System.nanoTime() : 0;
            Thread thread = Thread.currentThread();
            ClassLoader previous = scope == null ? null : thread.getContextClassLoader();
            boolean switchScope = scope != null && scope != previous;
            if (switchScope) { thread.setContextClassLoader(scope); }
            try {
                run();
            } catch (Exception | LinkageError exception) {
                metric.failures++;
                if (disableOnFailure(exception)) {
                    close();
                    System.err.println("[Agility] Disabled failing callback " + metric.mod + "/" + metric.name);
                }
                exception.printStackTrace(System.err);
            } finally {
                if (switchScope) { thread.setContextClassLoader(previous); }
                if (sampled) { metric.finish(started); }
            }
        }

        @Override public final boolean isActive() {
            assertThread();
            return metric.active;
        }
    }

    private final class TickTask extends Task {
        private final TickCallback callback;
        private final long order;
        private long due;

        TickTask(CallbackMetric metric, TickCallback callback, long due, long order) {
            super(metric);
            this.callback = callback;
            this.due = due;
            this.order = order;
        }

        @Override void run() throws Exception { callback.run(tick); }

        @Override public void close() {
            synchronized (Engine.this) {
                assertThread();
                metric.active = false;
                scheduled.remove(this);
            }
        }
    }

    private final class FrameTask extends Task {
        private final Runnable callback;

        FrameTask(CallbackMetric metric, Runnable callback) {
            super(metric);
            this.callback = callback;
        }

        @Override void run() { callback.run(); }

        @Override public void close() {
            synchronized (Engine.this) {
                assertThread();
                if (!metric.active) { return; }
                metric.active = false;
                frames = java.util.Arrays.stream(frames).filter(task -> task != this).toArray(FrameTask[]::new);
            }
        }
    }

    private final class HudTask extends Task {
        private final HudCallback callback;
        private Canvas canvas;
        HudTask(CallbackMetric metric, HudCallback callback) { super(metric); this.callback = callback; }
        @Override void run() throws Exception { callback.render(canvas); }
        @Override public void close() {
            synchronized (Engine.this) {
                assertThread();
                metric.active = false;
                hud = java.util.Arrays.stream(hud).filter(task -> task != this).toArray(HudTask[]::new);
            }
        }
    }

    private final class KeyTask extends Task {
        private final KeyCallback callback;
        private int key;
        private int scancode;
        private int action;
        private int modifiers;
        private boolean consumed;
        KeyTask(CallbackMetric metric, KeyCallback callback) { super(metric); this.callback = callback; }
        @Override void run() throws Exception { consumed = callback.onKey(key, scancode, action, modifiers); }
        @Override public void close() {
            synchronized (Engine.this) {
                assertThread();
                metric.active = false;
                keys = java.util.Arrays.stream(keys).filter(task -> task != this).toArray(KeyTask[]::new);
            }
        }
    }

    private synchronized Subscription registerWorld(String mod, String name, WorldCallback callback) {
        assertThread();
        Objects.requireNonNull(callback, "callback");
        WorldTask task = new WorldTask(metric(mod, name, "world", 1), callback);
        worlds = java.util.Arrays.copyOf(worlds, worlds.length + 1);
        worlds[worlds.length - 1] = task;
        return task;
    }

    private final class WorldTask extends Task {
        private final WorldCallback callback;
        private boolean present;
        WorldTask(CallbackMetric metric, WorldCallback callback) { super(metric); this.callback = callback; }
        @Override void run() throws Exception { callback.changed(present); }
        @Override public void close() {
            synchronized (Engine.this) {
                assertThread();
                metric.active = false;
                worlds = java.util.Arrays.stream(worlds).filter(task -> task != this).toArray(WorldTask[]::new);
            }
        }
    }

    private synchronized Subscription registerPlayer(String mod, String name, PlayerCallback callback, boolean join) {
        assertThread();
        requireServer("Player events");
        Objects.requireNonNull(callback, "callback");
        PlayerTask task = new PlayerTask(metric(mod, name, join ? "player-join" : "player-leave", 1), callback, join);
        if (join) {
            joins = java.util.Arrays.copyOf(joins, joins.length + 1);
            joins[joins.length - 1] = task;
        } else {
            leaves = java.util.Arrays.copyOf(leaves, leaves.length + 1);
            leaves[leaves.length - 1] = task;
        }
        return task;
    }

    private synchronized Subscription registerStop(String mod, String name, Runnable callback) {
        assertThread();
        requireServer("Server lifecycle events");
        Objects.requireNonNull(callback, "callback");
        StopTask task = new StopTask(metric(mod, name, "server-stopping", 1), callback);
        stops = java.util.Arrays.copyOf(stops, stops.length + 1);
        stops[stops.length - 1] = task;
        return task;
    }

    private synchronized Subscription registerCommand(String mod, String name, int permissionLevel, CommandCallback callback) {
        assertThread();
        requireServer("Commands");
        Objects.requireNonNull(callback, "callback");
        if (name == null || !name.matches("[a-z0-9_-]{1,32}")) {
            throw new IllegalArgumentException("Command names use 1-32 lowercase letters, digits, '_' or '-': " + name);
        }
        if (permissionLevel < 0 || permissionLevel > 4) { throw new IllegalArgumentException("permissionLevel must be 0-4"); }
        for (CommandTask existing : commands) {
            if (existing.command.equals(name)) {
                throw new IllegalArgumentException("Command /" + name + " is already registered by " + existing.metric.mod);
            }
        }
        CommandTask task = new CommandTask(metric(mod, "command/" + name, "command", 1), name, permissionLevel, callback);
        try { server.install(task); }
        catch (RuntimeException exception) { task.metric.active = false; throw exception; }
        commands.add(task);
        return task;
    }

    private void requireServer(String feature) {
        if (server == null) { throw new UnsupportedOperationException(feature + " are only available on a dedicated server"); }
    }

    private final class PlayerTask extends Task {
        private final PlayerCallback callback;
        private final boolean join;
        private PlayerView player;
        PlayerTask(CallbackMetric metric, PlayerCallback callback, boolean join) { super(metric); this.callback = callback; this.join = join; }
        @Override void run() throws Exception { callback.onPlayer(player); }
        @Override public void close() {
            synchronized (Engine.this) {
                assertThread();
                metric.active = false;
                if (join) { joins = java.util.Arrays.stream(joins).filter(task -> task != this).toArray(PlayerTask[]::new); }
                else { leaves = java.util.Arrays.stream(leaves).filter(task -> task != this).toArray(PlayerTask[]::new); }
            }
        }
    }

    private final class StopTask extends Task {
        private final Runnable callback;
        StopTask(CallbackMetric metric, Runnable callback) { super(metric); this.callback = callback; }
        @Override void run() { callback.run(); }
        @Override public void close() {
            synchronized (Engine.this) {
                assertThread();
                metric.active = false;
                stops = java.util.Arrays.stream(stops).filter(task -> task != this).toArray(StopTask[]::new);
            }
        }
    }

    private final class CommandTask extends Task implements ServerCommand {
        private final String command;
        private final int permissionLevel;
        private CommandCallback callback;
        private CommandSource source;
        private String arguments;
        private boolean succeeded;

        CommandTask(CallbackMetric metric, String command, int permissionLevel, CommandCallback callback) {
            super(metric);
            this.command = command;
            this.permissionLevel = permissionLevel;
            this.callback = callback;
        }

        @Override public String name() { return command; }
        @Override public String modId() { return metric.mod; }
        @Override public int permissionLevel() { return permissionLevel; }
        @Override public boolean enabled() { return metric.active; }

        @Override public boolean execute(CommandSource source, String arguments) {
            synchronized (Engine.this) {
                assertThread();
                if (!metric.active) {
                    source.fail("/" + command + " is disabled");
                    return false;
                }
                this.source = source;
                this.arguments = arguments;
                succeeded = false;
                try { invoke(); }
                finally { this.source = null; this.arguments = null; }
                return succeeded;
            }
        }

        @Override void run() throws Exception {
            callback.run(source, arguments);
            succeeded = true;
        }

        @Override boolean disableOnFailure(Throwable exception) {
            source.fail("/" + command + " failed: " + exception.getClass().getSimpleName()
                    + (exception.getMessage() == null ? "" : ": " + exception.getMessage()));
            System.err.println("[Agility] Command /" + command + " from " + metric.mod + " failed");
            return false;
        }

        @Override public void close() {
            synchronized (Engine.this) {
                assertThread();
                metric.active = false;
                callback = null;
                commands.remove(this);
            }
        }
    }
}
