package dev.agility.api.ui;

public final class Animation {
    private static final boolean REDUCED = Boolean.getBoolean("agility.reducedMotion");
    private float from;
    private float to;
    private long start;
    private long duration = 200_000_000L;
    private Easing easing = Easing.OUT_CUBIC;

    public Animation(float value) { from = to = value; }

    public static boolean reducedMotion() { return REDUCED; }

    public Animation duration(int millis) {
        if (millis < 0) { throw new IllegalArgumentException("Duration must be >= 0"); }
        duration = millis * 1_000_000L;
        return this;
    }

    public Animation easing(Easing easing) {
        this.easing = java.util.Objects.requireNonNull(easing, "easing");
        return this;
    }

    public Animation to(float target) {
        if (target == to) { return this; }
        long now = System.nanoTime();
        from = value(now);
        to = target;
        start = now;
        return this;
    }

    public Animation snap(float value) {
        from = to = value;
        start = 0;
        return this;
    }

    public float value() { return value(System.nanoTime()); }
    public float target() { return to; }
    public boolean running() { return from != to && System.nanoTime() - start < duration && !REDUCED; }

    private float value(long now) {
        if (from == to || REDUCED || duration == 0) { return to; }
        float t = (now - start) / (float) duration;
        return t >= 1 ? to : from + (to - from) * easing.apply(t);
    }
}
