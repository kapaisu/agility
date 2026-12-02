package dev.agility.loader;

final class CallbackMetric {
    final String mod;
    final String name;
    final String kind;
    final int interval;
    final int sampleEvery;
    long calls;
    long samples;
    long sampledNanos;
    long maxSampledNanos;
    long failures;
    boolean active = true;
    private int untilSample;

    CallbackMetric(String mod, String name, String kind, int interval, int sampleEvery) {
        this.mod = mod;
        this.name = name;
        this.kind = kind;
        this.interval = interval;
        this.sampleEvery = sampleEvery;
    }

    boolean begin() {
        calls++;
        if (sampleEvery == 0) { return false; }
        if (untilSample > 0) {
            untilSample--;
            return false;
        }
        untilSample = sampleEvery - 1;
        return true;
    }

    void finish(long started) {
        long elapsed = Math.max(0, System.nanoTime() - started);
        samples++;
        sampledNanos += elapsed;
        maxSampledNanos = Math.max(maxSampledNanos, elapsed);
    }
}
