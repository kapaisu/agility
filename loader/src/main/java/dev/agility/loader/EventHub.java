package dev.agility.loader;

import dev.agility.api.Subscription;
import dev.agility.api.event.EntityRenderEvent;
import dev.agility.api.event.PacketEvent;
import dev.agility.api.event.WorldRenderEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

final class EventHub {
    @FunctionalInterface interface Handler<T> { boolean handle(T event) throws Exception; }
    final Channel<PacketEvent> packets = new Channel<>("packet");
    final Channel<WorldRenderEvent> worlds = new Channel<>("world-render");
    final Channel<EntityRenderEvent> entities = new Channel<>("entity-render");
    private final int sampleEvery;
    private final dev.agility.api.thread.ThreadGuard renderThread = new dev.agility.api.thread.ThreadGuard("Rendering callbacks");
    EventHub(int sampleEvery) { this.sampleEvery = sampleEvery; }

    boolean packet(Object connection, Object packet, boolean outbound) {
        return !packets.listeners.isEmpty() && packets.dispatch(new PacketEvent(connection, packet, outbound));
    }
    void world(Object renderer, Object camera) {
        renderThread.check();
        if (!worlds.listeners.isEmpty()) { worlds.dispatch(new WorldRenderEvent(renderer, camera)); }
    }
    void entity(Object state, Object camera, double x, double y, double z, Object pose, Object collector) {
        renderThread.check();
        if (!entities.listeners.isEmpty()) { entities.dispatch(new EntityRenderEvent(state, camera, x, y, z, pose, collector)); }
    }
    List<CallbackMetric> metrics() {
        List<CallbackMetric> result = new ArrayList<>();
        packets.snapshot(result); worlds.snapshot(result); entities.snapshot(result);
        return result;
    }

    final class Channel<T> {
        private final String kind;
        private volatile List<Listener<T>> listeners = List.of();
        private final List<Listener<T>> all = new ArrayList<>();
        Channel(String kind) { this.kind = kind; }
        synchronized Subscription register(String mod, String name, ClassLoader scope, Handler<T> callback) {
            Listener<T> listener = new Listener<>(this, mod, name, scope, Objects.requireNonNull(callback));
            List<Listener<T>> updated = new ArrayList<>(listeners); updated.add(listener);
            all.add(listener); listeners = List.copyOf(updated);
            return listener;
        }
        boolean dispatch(T event) {
            List<Listener<T>> current = listeners;
            for (int i = 0; i < current.size(); i++) {
                if (current.get(i).invoke(event)) { return true; }
            }
            return false;
        }
        synchronized void remove(Listener<T> listener) {
            List<Listener<T>> updated = new ArrayList<>(listeners); updated.remove(listener); listeners = List.copyOf(updated);
        }
        synchronized void snapshot(List<CallbackMetric> result) {
            for (Listener<T> listener : all) { result.add(listener.metric()); }
        }
    }

    private final class Listener<T> implements Subscription {
        private final Channel<T> channel;
        private final String mod;
        private final String name;
        private volatile ClassLoader scope;
        private volatile Handler<T> callback;
        private final AtomicBoolean active = new AtomicBoolean(true);
        private final AtomicLong calls = new AtomicLong(), failures = new AtomicLong(), samples = new AtomicLong();
        private final AtomicLong nanos = new AtomicLong(), maximum = new AtomicLong();
        Listener(Channel<T> channel, String mod, String name, ClassLoader scope, Handler<T> callback) {
            this.channel = channel; this.mod = mod; this.name = name; this.scope = scope; this.callback = callback;
        }
        boolean invoke(T event) {
            Handler<T> handler = callback;
            ClassLoader context = scope;
            if (handler == null || !active.get()) { return false; }
            long call = calls.getAndIncrement();
            boolean sampled = sampleEvery > 0 && call % sampleEvery == 0;
            long started = sampled ? System.nanoTime() : 0;
            Thread thread = Thread.currentThread(); ClassLoader previous = thread.getContextClassLoader();
            if (context != null && context != previous) { thread.setContextClassLoader(context); }
            try { return handler.handle(event); }
            catch (Exception | LinkageError exception) {
                failures.incrementAndGet();
                if (active.compareAndSet(true, false)) {
                    release();
                    System.err.println("[Agility] Disabled failing event callback " + mod + "/" + name);
                    exception.printStackTrace(System.err);
                }
                return false;
            } finally {
                if (thread.getContextClassLoader() != previous) { thread.setContextClassLoader(previous); }
                if (sampled) {
                    long elapsed = System.nanoTime() - started;
                    nanos.addAndGet(elapsed); maximum.accumulateAndGet(elapsed, Math::max); samples.incrementAndGet();
                }
            }
        }
        CallbackMetric metric() {
            CallbackMetric result = new CallbackMetric(mod, name, channel.kind, 1, sampleEvery);
            result.calls = calls.get(); result.failures = failures.get(); result.samples = samples.get();
            result.sampledNanos = nanos.get(); result.maxSampledNanos = maximum.get(); result.active = active.get();
            return result;
        }
        @Override public boolean isActive() { return active.get(); }
        @Override public void close() { if (active.compareAndSet(true, false)) { release(); } }

        private void release() {
            channel.remove(this);
            callback = null;
            scope = null;
        }
    }
}
