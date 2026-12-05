package dev.agility.loader;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EventHubTest {
    @Test void renderCallbacksRejectNetworkThreadDispatch() throws Exception {
        Engine engine = new Engine(0); int[] callbacks = {0};
        engine.context("test").onWorldRender("world", event -> callbacks[0]++);
        List<Throwable> failures = new ArrayList<>();
        Thread network = new Thread(() -> {
            try { engine.events.world("renderer", "camera"); }
            catch (Throwable failure) { failures.add(failure); }
            try { engine.events.entity("state", "camera", 0, 0, 0, "pose", "collector"); }
            catch (Throwable failure) { failures.add(failure); }
        }, "test-network");
        network.start(); network.join();
        assertEquals(2, failures.size());
        assertTrue(failures.stream().allMatch(failure -> failure instanceof IllegalStateException));
        assertEquals(0, callbacks[0]);
    }
    @Test void packetsCanBeConsumedAndSubscriptionsCancelled() {
        Engine engine = new Engine(1);
        var context = engine.context("events");
        List<Boolean> calls = new ArrayList<>();
        var first = context.onPacket("first", event -> { calls.add(event.outbound()); return event.outbound(); });
        context.onPacket("second", event -> { calls.add(false); return false; });
        assertTrue(engine.events.packet("connection", "packet", true));
        assertEquals(List.of(true), calls);
        first.close(); calls.clear();
        assertFalse(engine.events.packet("connection", "packet", true));
        assertEquals(List.of(false), calls);
        assertFalse(first.isActive());
        assertTrue(engine.report().contains("\"kind\": \"packet\""));
        assertThrows(IllegalArgumentException.class, () -> context.afterFrame("second", () -> {}));
    }

    @Test void cancelledListenersReleaseTheirCallbacks() throws Exception {
        Engine engine = new Engine(1);
        List<java.lang.ref.WeakReference<Object>> references = new ArrayList<>();
        hold(engine.context("events"), references).close();
        for (int attempt = 0; attempt < 50 && references.get(0).get() != null; attempt++) { System.gc(); Thread.sleep(10); }
        assertNull(references.get(0).get());
        assertTrue(engine.report().contains("\"name\": \"held\""));
    }

    private static dev.agility.api.Subscription hold(dev.agility.api.ModContext context, List<java.lang.ref.WeakReference<Object>> references) {
        Object captured = new Object();
        references.add(new java.lang.ref.WeakReference<>(captured));
        return context.onPacket("held", event -> captured.hashCode() == 0);
    }

    @Test void concurrentNetworkDispatchHasAccurateCountsAndRestoresThreadContext() throws Exception {
        Engine engine = new Engine(1);
        ClassLoader scope = new ClassLoader(getClass().getClassLoader()) {};
        var context = engine.context("events", scope);
        context.onPacket("network", event -> { assertSame(scope, Thread.currentThread().getContextClassLoader()); return false; });
        List<Thread> workers = new ArrayList<>();
        List<Throwable> failures = java.util.Collections.synchronizedList(new ArrayList<>());
        for (int i = 0; i < 4; i++) {
            Thread worker = new Thread(() -> {
                try {
                    ClassLoader previous = Thread.currentThread().getContextClassLoader();
                    for (int call = 0; call < 1000; call++) { engine.events.packet("connection", "packet", false); }
                    assertSame(previous, Thread.currentThread().getContextClassLoader());
                } catch (Throwable failure) { failures.add(failure); }
            });
            workers.add(worker); worker.start();
        }
        for (Thread worker : workers) { worker.join(); }
        assertTrue(failures.isEmpty(), failures.toString());
        CallbackMetric metric = engine.events.metrics().getFirst();
        assertEquals(4000, metric.calls); assertEquals(4000, metric.samples); assertEquals(0, metric.failures);
    }

    @Test void linkageErrorsInListenersAreContained() {
        Engine engine = new Engine(0);
        var context = engine.context("events");
        List<String> calls = new ArrayList<>();
        context.onWorldRender("bad", event -> { throw new AbstractMethodError("expected event failure"); });
        context.onWorldRender("world", event -> calls.add("world"));
        var originalError = System.err;
        try (var error = new java.io.PrintStream(new java.io.ByteArrayOutputStream())) {
            System.setErr(error);
            engine.events.world("renderer", "camera");
            engine.events.world("renderer", "camera");
        } finally { System.setErr(originalError); }
        assertEquals(List.of("world", "world"), calls);
        assertEquals(1, engine.events.metrics().getFirst().failures);
        assertFalse(engine.events.metrics().getFirst().active);
    }

    @Test void renderContextsAreDeliveredAndFailingListenersDoNotStopOthers() {
        Engine engine = new Engine(0);
        var context = engine.context("events");
        List<String> calls = new ArrayList<>();
        context.onWorldRender("bad", event -> { throw new IllegalStateException("expected event failure"); });
        context.onWorldRender("world", event -> { assertEquals("camera", event.camera()); calls.add("world"); });
        context.onEntityRender("entity", event -> { assertEquals(2.0, event.y()); assertEquals("pose", event.poseStack()); calls.add("entity"); });
        engine.events.world("renderer", "camera"); engine.events.world("renderer", "camera");
        engine.events.entity("state", "camera", 1, 2, 3, "pose", "collector");
        assertEquals(List.of("world", "world", "entity"), calls);
        assertEquals(1, engine.events.metrics().getFirst().failures);
        assertFalse(engine.events.metrics().getFirst().active);
    }
}
