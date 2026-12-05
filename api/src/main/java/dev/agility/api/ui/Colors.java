package dev.agility.api.ui;

public final class Colors {
    private Colors() {}

    public static int argb(int alpha, int red, int green, int blue) {
        return (alpha & 255) << 24 | (red & 255) << 16 | (green & 255) << 8 | blue & 255;
    }

    public static int alpha(int argb) { return argb >>> 24; }

    public static int withAlpha(int argb, float alpha) {
        return Math.round(Math.max(0, Math.min(1, alpha)) * 255) << 24 | argb & 0xffffff;
    }

    public static int fade(int argb, float factor) {
        return Math.round((argb >>> 24) * Math.max(0, Math.min(1, factor))) << 24 | argb & 0xffffff;
    }

    public static int mix(int from, int to, float t) {
        if (t <= 0) { return from; }
        if (t >= 1) { return to; }
        int a = channel(from >>> 24, to >>> 24, t), r = channel(from >> 16 & 255, to >> 16 & 255, t);
        int g = channel(from >> 8 & 255, to >> 8 & 255, t), b = channel(from & 255, to & 255, t);
        return a << 24 | r << 16 | g << 8 | b;
    }

    private static int channel(int from, int to, float t) { return Math.round(from + (to - from) * t); }
}
