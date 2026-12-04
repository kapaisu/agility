package dev.agility.loader;

import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicLongArray;
import java.util.concurrent.atomic.LongAdder;

final class HookMetric {
    static final long NOT_SAMPLED = Long.MIN_VALUE;
    private static final int BUCKETS = 248;
    private final int sampleEvery;
    private final LongAdder calls = new LongAdder();
    private final LongAdder failures = new LongAdder();
    private final LongAdder samples = new LongAdder();
    private final LongAdder sampledNanos = new LongAdder();
    private final AtomicLong maximum = new AtomicLong();
    private final AtomicLongArray histogram = new AtomicLongArray(BUCKETS);

    HookMetric(int sampleEvery) {
        if (sampleEvery < 0) { throw new IllegalArgumentException("Hook sampling must be >= 0"); }
        this.sampleEvery = sampleEvery;
    }

    long begin() {
        calls.increment();
        if (sampleEvery == 0 || (sampleEvery > 1 && ThreadLocalRandom.current().nextInt(sampleEvery) != 0)) { return NOT_SAMPLED; }
        return System.nanoTime();
    }

    void end(long started) {
        if (started == NOT_SAMPLED) { return; }
        long elapsed = Math.max(0, System.nanoTime() - started);
        samples.increment();
        sampledNanos.add(elapsed);
        maximum.accumulateAndGet(elapsed, Math::max);
        histogram.incrementAndGet(bucket(elapsed));
    }

    void failed() { failures.increment(); }

    static int bucket(long nanos) {
        if (nanos < 4) { return (int) nanos; }
        int high = 63 - Long.numberOfLeadingZeros(nanos);
        return 4 * (high - 1) + (int) ((nanos >>> (high - 2)) & 3);
    }

    static long upperBound(int bucket) {
        if (bucket < 4) { return bucket; }
        int high = bucket / 4 + 1;
        long lower = (4L + bucket % 4) << (high - 2);
        return lower + (1L << (high - 2)) - 1;
    }

    record Snapshot(long calls, long samples, long sampledNanos, long maxNanos, long p95Nanos, long p99Nanos, long failures) {
        long meanNanos() { return samples == 0 ? -1 : sampledNanos / samples; }
        long estimatedTotalNanos() { return samples == 0 ? -1 : Math.round((double) sampledNanos / samples * calls); }
    }

    Snapshot snapshot() {
        long[] counts = new long[BUCKETS];
        long total = 0;
        for (int index = 0; index < BUCKETS; index++) { counts[index] = histogram.get(index); total += counts[index]; }
        return new Snapshot(calls.sum(), samples.sum(), sampledNanos.sum(), maximum.get(),
                percentile(counts, total, 0.95), percentile(counts, total, 0.99), failures.sum());
    }

    private static long percentile(long[] counts, long total, double quantile) {
        if (total == 0) { return -1; }
        long rank = (long) Math.ceil(quantile * total);
        long seen = 0;
        for (int index = 0; index < counts.length; index++) {
            seen += counts[index];
            if (seen >= rank) { return upperBound(index); }
        }
        return upperBound(counts.length - 1);
    }
}
