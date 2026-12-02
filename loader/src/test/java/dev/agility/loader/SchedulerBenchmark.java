package dev.agility.loader;

import java.lang.management.ManagementFactory;

/** A diagnostic microbenchmark, not an FPS or power benchmark. Results depend on JVM and hardware. */
public final class SchedulerBenchmark {
    private SchedulerBenchmark() {}

    public static void main(String[] arguments) {
        int sampleEvery = arguments.length == 0 ? 64 : Integer.parseInt(arguments[0]);
        Engine engine = new Engine(sampleEvery);
        ClassLoader scope = new ClassLoader(SchedulerBenchmark.class.getClassLoader()) {};
        var context = engine.context("benchmark", scope);
        long[] calls = new long[1];
        for (int i = 0; i < 100; i++) {
            context.everyTicks("task-" + i, 20, tick -> calls[0]++);
        }
        for (int i = 0; i < 50_000; i++) { engine.tick(); }
        calls[0] = 0;
        int iterations = 200_000;
        var bean = ManagementFactory.getThreadMXBean();
        com.sun.management.ThreadMXBean allocations = bean instanceof com.sun.management.ThreadMXBean extended
                && extended.isThreadAllocatedMemorySupported() ? extended : null;
        if (allocations != null) { allocations.setThreadAllocatedMemoryEnabled(true); }
        long threadId = Thread.currentThread().threadId();
        long beforeBytes = allocations == null ? 0 : allocations.getThreadAllocatedBytes(threadId);
        long started = System.nanoTime();
        for (int i = 0; i < iterations; i++) { engine.tick(); }
        long elapsed = System.nanoTime() - started;
        long bytes = allocations == null ? -1 : allocations.getThreadAllocatedBytes(threadId) - beforeBytes;
        if (calls[0] != 1_000_000) { throw new AssertionError("Wrong callback count: " + calls[0]); }
        System.out.println("100 callbacks every 20 ticks with isolated mod context; " + iterations + " measured ticks; profileEvery=" + sampleEvery);
        System.out.printf(java.util.Locale.ROOT, "%.1f ns/tick; %,d callback invocations; allocated bytes=%d%n",
                (double) elapsed / iterations, calls[0], bytes);
        System.out.println("A per-tick callback design would make 20,000,000 invocations here. This does not establish an FPS or power improvement.");
    }
}
