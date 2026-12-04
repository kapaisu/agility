package dev.agility.loader;

import dev.agility.api.transform.HookPoint;
import dev.agility.api.transform.MethodTarget;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProfilingTest {
    @Test void budgetRunsAtLeastOneTaskDefersTheRestInOrderAndCountsOverruns() {
        ClientTasks tasks = new ClientTasks(1_000_000);
        var scheduler = tasks.scoped(null);
        List<Integer> order = new ArrayList<>();
        for (int index = 0; index < 3; index++) {
            int value = index;
            scheduler.execute(() -> { order.add(value); sleep(3); });
        }
        tasks.drain();
        assertEquals(List.of(0), order);
        scheduler.execute(() -> order.add(9));
        tasks.drain();
        tasks.drain();
        assertEquals(List.of(0, 1, 2), order);
        tasks.drain();
        assertEquals(List.of(0, 1, 2, 9), order);
        ClientTasks.Stats stats = tasks.stats();
        assertEquals(4, stats.submitted());
        assertEquals(4, stats.executed());
        assertEquals(0, stats.depth());
        assertEquals(3, stats.maxDepth());
        assertEquals(2 + 2 + 1, stats.deferred());
        assertEquals(3, stats.overruns());
        assertEquals(4, stats.drains());
        assertTrue(stats.maxDrainNanos() >= 3_000_000);
    }

    @Test void unlimitedBudgetDrainsEverythingPresentAndDefersNestedWork() {
        ClientTasks tasks = new ClientTasks(0);
        var scheduler = tasks.scoped(null);
        List<Integer> order = new ArrayList<>();
        scheduler.execute(() -> { order.add(1); sleep(2); scheduler.execute(() -> order.add(3)); });
        scheduler.execute(() -> { order.add(2); sleep(2); });
        tasks.drain();
        assertEquals(List.of(1, 2), order);
        assertEquals(0, tasks.stats().overruns());
        tasks.drain();
        assertEquals(List.of(1, 2, 3), order);
    }

    @Test void budgetsAreConfigurablePerSideAndReported() {
        System.setProperty("agility.clientTaskBudgetMillis", "0.5");
        try {
            Engine engine = new Engine(0);
            assertEquals(500_000, engine.taskStats().budgetNanos());
            assertTrue(engine.report().contains("\"taskQueue\": {\"budgetNanos\": 500000"));
            System.setProperty("agility.clientTaskBudgetMillis", "-1");
            assertThrows(IllegalArgumentException.class, () -> new Engine(0));
        } finally { System.clearProperty("agility.clientTaskBudgetMillis"); }
        assertEquals(2_000_000, new Engine(0).taskStats().budgetNanos());
    }

    @Test void histogramBucketsCoverEveryDurationWithinTwentyFivePercent() {
        for (long nanos : new long[]{0, 1, 3, 4, 7, 8, 9, 15, 16, 1000, 1_234_567, 999_999_999_999L, Long.MAX_VALUE}) {
            int bucket = HookMetric.bucket(nanos);
            assertTrue(HookMetric.upperBound(bucket) >= nanos, () -> "upper bound below " + nanos);
            if (bucket > 0) { assertTrue(HookMetric.upperBound(bucket - 1) < nanos, () -> "previous bucket covers " + nanos); }
            long limit = nanos > Long.MAX_VALUE / 2 ? Long.MAX_VALUE : Math.max(3, nanos + nanos / 4);
            assertTrue(HookMetric.upperBound(bucket) <= limit, () -> "bucket too wide for " + nanos);
        }
    }

    @Test void methodHooksReportCallsSamplesPercentilesFailuresAndTargets() throws Exception {
        HookRegistry hooks = new HookRegistry(1);
        var target = new MethodTarget("hookfixture.Target", "integer", "(Z)I");
        hooks.register("timed/slow", target, HookPoint.HEAD, () -> sleep(1));
        boolean[] fail = {false};
        hooks.register("timed/fragile", target, HookPoint.RETURN, () -> { if (fail[0]) { throw new IllegalStateException("expected hook failure"); } });
        byte[] transformed = hooks.transform(HookRegistryTest.fixture());
        hooks.freeze();
        var method = HookRegistryTest.define(transformed).getMethod("integer", boolean.class);
        for (int index = 0; index < 5; index++) { method.invoke(null, true); }
        fail[0] = true;
        method.invoke(null, false);
        method.invoke(null, false);
        var profiles = hooks.profiles();
        var slow = profiles.get(0);
        assertEquals("timed", slow.mod());
        assertEquals("slow", slow.name());
        assertEquals("observer", slow.kind());
        assertEquals("hookfixture.Target.integer(Z)I", slow.target());
        assertEquals("HEAD", slow.point());
        assertEquals(7, slow.metric().calls());
        assertEquals(7, slow.metric().samples());
        assertTrue(slow.metric().p95Nanos() >= 1_000_000);
        assertTrue(slow.metric().p99Nanos() >= slow.metric().p95Nanos());
        assertTrue(slow.metric().estimatedTotalNanos() >= 7_000_000);
        var fragile = profiles.get(1);
        assertEquals("RETURN", fragile.point());
        assertEquals(6, fragile.metric().calls());
        assertEquals(1, fragile.metric().failures());
        assertFalse(fragile.active());
        String report = new Engine(0).report(profiles);
        assertTrue(report.contains("\"mod\": \"timed\", \"name\": \"slow\", \"kind\": \"observer\", \"target\": \"hookfixture.Target.integer(Z)I\", \"point\": \"HEAD\", \"calls\": 7"));
        assertTrue(report.contains("\"failures\": 1, \"active\": false"));
    }

    @Test void concurrentCallsAreCountedExactlyAndSampledAtTheConfiguredRate() throws Exception {
        HookMetric metric = new HookMetric(16);
        Thread[] workers = new Thread[8];
        for (int index = 0; index < workers.length; index++) {
            workers[index] = new Thread(() -> { for (int call = 0; call < 50_000; call++) { metric.end(metric.begin()); } });
            workers[index].start();
        }
        for (Thread worker : workers) { worker.join(); }
        var snapshot = metric.snapshot();
        assertEquals(400_000, snapshot.calls());
        assertEquals(25_000, snapshot.samples(), 1_500);
    }

    @Test void disabledSamplingStillCountsCalls() {
        HookMetric metric = new HookMetric(0);
        for (int index = 0; index < 10; index++) { metric.end(metric.begin()); }
        var snapshot = metric.snapshot();
        assertEquals(10, snapshot.calls());
        assertEquals(0, snapshot.samples());
        assertEquals(-1, snapshot.p95Nanos());
        assertEquals(-1, snapshot.estimatedTotalNanos());
    }

    private static void sleep(long millis) {
        try { Thread.sleep(millis); } catch (InterruptedException exception) { Thread.currentThread().interrupt(); }
    }
}
