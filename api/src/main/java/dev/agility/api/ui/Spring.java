package dev.agility.api.ui;

public final class Spring {
    private static final float STEP = 1 / 240f;
    private float value;
    private float velocity;
    private float target;
    private float stiffness = 280;
    private float damping = 34;
    private long last;

    public Spring(float value) { this.value = target = value; }

    public Spring stiffness(float stiffness) {
        if (!(stiffness > 0)) { throw new IllegalArgumentException("Stiffness must be > 0"); }
        this.stiffness = stiffness;
        return this;
    }

    public Spring damping(float damping) {
        if (!(damping >= 0)) { throw new IllegalArgumentException("Damping must be >= 0"); }
        this.damping = damping;
        return this;
    }

    public Spring to(float target) { this.target = target; return this; }

    public Spring snap(float value) {
        this.value = target = value;
        velocity = 0;
        return this;
    }

    public float target() { return target; }
    public float velocity() { return velocity; }
    public boolean settled() { return value == target && velocity == 0; }

    public float value() {
        long now = System.nanoTime();
        float elapsed = last == 0 ? 0 : Math.min((now - last) / 1e9f, 0.1f);
        last = now;
        if (settled()) { return value; }
        if (Animation.reducedMotion()) { return snap(target).value; }
        while (elapsed > 0) {
            float step = Math.min(elapsed, STEP);
            velocity += (stiffness * (target - value) - damping * velocity) * step;
            value += velocity * step;
            elapsed -= step;
        }
        if (Math.abs(target - value) < 0.002f && Math.abs(velocity) < 0.01f) { snap(target); }
        return value;
    }
}
