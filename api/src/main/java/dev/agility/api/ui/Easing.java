package dev.agility.api.ui;

@FunctionalInterface
public interface Easing {
    float apply(float t);

    Easing LINEAR = t -> t;
    Easing OUT_QUAD = t -> 1 - (1 - t) * (1 - t);
    Easing OUT_CUBIC = t -> 1 - (1 - t) * (1 - t) * (1 - t);
    Easing OUT_QUINT = t -> { float u = 1 - t; return 1 - u * u * u * u * u; };
    Easing OUT_EXPO = t -> t >= 1 ? 1 : 1 - (float) Math.pow(2, -10 * t);
    Easing IN_OUT_CUBIC = t -> t < 0.5f ? 4 * t * t * t : 1 - (-2 * t + 2) * (-2 * t + 2) * (-2 * t + 2) / 2;
    Easing OUT_BACK = t -> { float u = t - 1; return 1 + 2.70158f * u * u * u + 1.70158f * u * u; };

    static Easing cubicBezier(float x1, float y1, float x2, float y2) {
        if (x1 < 0 || x1 > 1 || x2 < 0 || x2 > 1) { throw new IllegalArgumentException("x1 and x2 must be between 0 and 1"); }
        float cx = 3 * x1, bx = 3 * (x2 - x1) - cx, ax = 1 - cx - bx;
        float cy = 3 * y1, by = 3 * (y2 - y1) - cy, ay = 1 - cy - by;
        return t -> {
            if (t <= 0) { return 0; }
            if (t >= 1) { return 1; }
            float s = t;
            for (int i = 0; i < 8; i++) {
                float x = ((ax * s + bx) * s + cx) * s - t;
                float slope = (3 * ax * s + 2 * bx) * s + cx;
                if (Math.abs(x) < 1e-5f) { return ((ay * s + by) * s + cy) * s; }
                if (Math.abs(slope) < 1e-6f) { break; }
                s -= x / slope;
            }
            float low = 0, high = 1;
            s = t;
            for (int i = 0; i < 24; i++) {
                float x = ((ax * s + bx) * s + cx) * s;
                if (Math.abs(x - t) < 1e-5f) { break; }
                if (x < t) { low = s; } else { high = s; }
                s = (low + high) / 2;
            }
            return ((ay * s + by) * s + cy) * s;
        };
    }
}
