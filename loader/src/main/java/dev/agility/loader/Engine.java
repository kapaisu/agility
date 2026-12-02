package dev.agility.loader;

import dev.agility.api.ModContext;
import dev.agility.api.Subscription;
import dev.agility.api.TickCallback;
import dev.agility.api.ClientAccess;
import dev.agility.api.KeyCallback;
import dev.agility.api.ModInfo;
import dev.agility.api.WorldCallback;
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

/** One engine per client. Work is confined to the client thread; reporting takes the same lock. */
final class Engine {
    private final Thread owner = Thread.currentThread();
    private final int sampleEvery;
    private final ClientAccess client;
    private final Path configuration;
    private final List<ModInfo> mods;
    final EventHub events;
    private final ClientTasks clientTasks = new ClientTasks();
    private final PriorityQueue<TickTask> scheduled = new PriorityQueue<>(
            Comparator.comparingLong((TickTask task) -> task.due).thenComparingLong(task -> task.order));
    private final List<CallbackMetric> metrics = new ArrayList<>();
    private final Set<String> names = new HashSet<>();
    private final Map<String, ClassLoader> scopes = new HashMap<>();
    private FrameTask[] frames = new FrameTask[0];
    private HudTask[] hud = new HudTask[0];
    private KeyTask[] keys = new KeyTask[0];
    private WorldTask[] worlds = new WorldTask[0];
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
        if (sampleEvery < 0) { throw new IllegalArgumentException("profileEvery must be >= 0"); }
        this.sampleEvery = sampleEvery;
        this.client = client;
        this.configuration = configuration;
        this.mods = List.copyOf(mods);
        this.events = new EventHub(sampleEvery);
    }

    ModContext context(String modId) {
        assertThread();
        dev.agility.api.thread.ClientScheduler clientScheduler = clientTasks.scoped(scopes.get(modId));
        return new ModContext() {
            @Override public String modId() { return modId; }
            @Override public dev.agility.api.thread.ClientScheduler clientScheduler() { return clientScheduler; }

            @Override public Subscription everyTicks(String name, int intervalTicks, TickCallback callback) {
                return registerTick(modId, name, intervalTicks, callback);
            }

            @Override public Subscription afterFrame(String name, Runnable callback) {
                return registerFrame(modId, name, callback);
            }

            @Override public Subscription onHud(String name, HudCallback callback) {
                return registerHud(modId, name, callback);
            }

            @Override public Subscription onKey(String name, KeyCallback callback) {
                return registerKey(modId, name, callback);
            }

            @Override public ClientAccess client() {
                assertThread();
                if (client == null) { throw new IllegalStateException("The Minecraft client bridge is not available"); }
                return client;
            }

            @Override public Path configDirectory() { return configuration.resolve(modId); }

            @Override public List<ModInfo> mods() { return mods; }

            @Override public Subscription onWorldChange(String name, WorldCallback callback) {
                return registerWorld(modId, name, callback);
            }
            @Override public Subscription onPacket(String name, PacketCallback callback) {
                Objects.requireNonNull(callback); reserve(modId, name);
                return events.packets.register(modId, name, scopes.get(modId), callback::onPacket);
            }
            @Override public Subscription onWorldRender(String name, EventCallback<WorldRenderEvent> callback) {
                Objects.requireNonNull(callback); reserve(modId, name);
                return events.worlds.register(modId, name, scopes.get(modId), event -> { callback.onEvent(event); return false; });
            }
            @Override public Subscription onEntityRender(String name, EventCallback<EntityRenderEvent> callback) {
                Objects.requireNonNull(callback); reserve(modId, name);
                return events.entities.register(modId, name, scopes.get(modId), event -> { callback.onEvent(event); return false; });
            }
        };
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

    synchronized String report() {
        List<CallbackMetric> snapshot = new ArrayList<>(metrics);
        snapshot.addAll(events.metrics());
        return ProfileReport.render(tick, frame, sampleEvery, snapshot);
    }

    private void assertThread() {
        if (Thread.currentThread() != owner) {
            throw new IllegalStateException("Agility callbacks must be registered, dispatched and cancelled on the client thread");
        }
    }

    private abstract class Task implements Subscription {
        final CallbackMetric metric;
        private final ClassLoader scope;

        Task(CallbackMetric metric) { this.metric = metric; this.scope = scopes.get(metric.mod); }

        abstract void run() throws Exception;

        final void invoke() {
            boolean sampled = metric.begin();
            long started = sampled ? System.nanoTime() : 0;
            Thread thread = Thread.currentThread();
            ClassLoader previous = scope == null ? null : thread.getContextClassLoader();
            boolean switchScope = scope != null && scope != previous;
            if (switchScope) { thread.setContextClassLoader(scope); }
            try {
                run();
            } catch (Exception exception) {
                metric.failures++;
                close();
                System.err.println("[Agility] Disabled failing callback " + metric.mod + "/" + metric.name);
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
}
