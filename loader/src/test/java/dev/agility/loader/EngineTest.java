package dev.agility.loader;

import dev.agility.api.Subscription;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class EngineTest {
    @Test void intervalWorkRunsOnlyWhenDueWithStableOrdering() {
        Engine engine = new Engine(0);
        var context = engine.context("test");
        List<String> calls = new ArrayList<>();
        context.everyTicks("slow", 20, tick -> calls.add("slow:" + tick));
        context.everyTicks("fast", 10, tick -> calls.add("fast:" + tick));
        for (int i = 0; i < 40; i++) { engine.tick(); }
        assertEquals(List.of("fast:10", "slow:20", "fast:20", "fast:30", "slow:40", "fast:40"), calls);
    }

    @Test void cancellationDuringDispatchAndRegistrationHaveDefinedBehavior() {
        Engine engine = new Engine(0);
        var context = engine.context("test");
        List<Long> calls = new ArrayList<>();
        Subscription[] self = new Subscription[1];
        self[0] = context.everyTicks("once", 1, tick -> {
            self[0].close();
            context.everyTicks("later", 2, calls::add);
        });
        for (int i = 0; i < 5; i++) { engine.tick(); }
        assertEquals(List.of(3L, 5L), calls);
        assertFalse(self[0].isActive());
    }

    @Test void frameMutationsDoNotSkipOtherCallbacksOrRunNewCallbacksEarly() {
        Engine engine = new Engine(0);
        var context = engine.context("test");
        List<String> calls = new ArrayList<>();
        Subscription[] self = new Subscription[1];
        self[0] = context.afterFrame("first", () -> {
            calls.add("first");
            self[0].close();
            context.afterFrame("third", () -> calls.add("third"));
        });
        context.afterFrame("second", () -> calls.add("second"));
        engine.frame();
        engine.frame();
        assertEquals(List.of("first", "second", "second", "third"), calls);
    }

    @Test void failingCallbackIsDisabledWithoutStoppingHealthyWork() {
        Engine engine = new Engine(1);
        var context = engine.context("test");
        Subscription broken = context.everyTicks("broken", 1, tick -> { throw new Exception("expected test failure"); });
        List<Long> healthy = new ArrayList<>();
        context.everyTicks("healthy", 1, healthy::add);
        var originalError = System.err;
        var captured = new java.io.ByteArrayOutputStream();
        try (var error = new java.io.PrintStream(captured)) {
            System.setErr(error);
            engine.tick();
            engine.tick();
        } finally { System.setErr(originalError); }
        assertTrue(captured.toString(java.nio.charset.StandardCharsets.UTF_8).contains("Disabled failing callback test/broken"));
        assertFalse(broken.isActive());
        assertEquals(List.of(1L, 2L), healthy);
        assertTrue(engine.report().contains("\"failures\": 1"));
    }

    @Test void linkageErrorsDisableTheCallbackInsteadOfReachingTheGameThread() {
        Engine engine = new Engine(0);
        var context = engine.context("test");
        Subscription broken = context.everyTicks("broken", 1, tick -> { throw new NoClassDefFoundError("expected test failure"); });
        List<Long> healthy = new ArrayList<>();
        context.everyTicks("healthy", 1, healthy::add);
        var originalError = System.err;
        var captured = new java.io.ByteArrayOutputStream();
        try (var error = new java.io.PrintStream(captured)) {
            System.setErr(error);
            engine.tick();
            engine.tick();
        } finally { System.setErr(originalError); }
        assertTrue(captured.toString(java.nio.charset.StandardCharsets.UTF_8).contains("Disabled failing callback test/broken"));
        assertFalse(broken.isActive());
        assertEquals(List.of(1L, 2L), healthy);
        assertTrue(engine.report().contains("\"failures\": 1"));
    }

    @Test void sparseProfilingAndDisabledProfilingReportHonestSampleCounts() {
        Engine sampled = new Engine(4);
        sampled.context("test").everyTicks("work", 1, tick -> {});
        for (int i = 0; i < 10; i++) { sampled.tick(); }
        assertTrue(sampled.report().contains("\"calls\": 10, \"samples\": 3"));
        Engine disabled = new Engine(0);
        disabled.context("test").everyTicks("work", 1, tick -> {});
        disabled.tick();
        assertTrue(disabled.report().contains("\"calls\": 1, \"samples\": 0"));
        assertTrue(disabled.report().contains("\"meanSampledNanos\": null"));
    }

    @Test void invalidAndDuplicateRegistrationsAreRejected() {
        Engine engine = new Engine(0);
        var context = engine.context("test");
        assertThrows(IllegalArgumentException.class, () -> context.everyTicks("bad", 0, tick -> {}));
        context.everyTicks("work", 1, tick -> {});
        assertThrows(IllegalArgumentException.class, () -> context.afterFrame("work", () -> {}));
        assertThrows(IllegalArgumentException.class, () -> context.afterFrame(" ", () -> {}));
    }

    @Test void backgroundRegistrationIsRejected() throws InterruptedException {
        Engine engine = new Engine(0);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread worker = new Thread(() -> {
            try { engine.context("test").everyTicks("unsafe", 1, tick -> {}); }
            catch (IllegalStateException exception) { failure.set(exception); }
        });
        worker.start();
        worker.join();
        assertInstanceOf(IllegalStateException.class, failure.get());
    }

    @Test void reportEscapesUnusualCallbackNames() {
        assertEquals("\"a\\\"b\\\\c\\n\\u0001\"", ProfileReport.quote("a\"b\\c\n\u0001"));
    }
}
