package dev.agility.bridge;

final class Masks {
    static final int MAX = 255;
    private static final int CORNER = 0, RING = 1, SHADOW = 2;
    private final Atlas atlas;
    private final IntTable cache = new IntTable(256);
    private int generation;

    Masks(Atlas atlas) { this.atlas = atlas; }

    int corner(int radius) { return lookup(CORNER, radius, 0, radius); }
    int ring(int radius, int thickness) { return lookup(RING, radius, thickness, radius); }
    int shadow(int radius, int blur) { return lookup(SHADOW, radius, blur, radius + blur * 2); }

    private int lookup(int kind, int a, int b, int size) {
        if (generation != atlas.generation) {
            cache.clear();
            generation = atlas.generation;
        }
        int key = kind << 20 | a << 10 | b;
        int position = cache.get(key);
        if (position >= 0) { return position; }
        position = atlas.allocate(size, size);
        if (position < 0) { return -1; }
        float[] coverage = switch (kind) {
            case CORNER -> ringCoverage(a, a);
            case RING -> ringCoverage(a, b);
            default -> shadowTile(a, b);
        };
        atlas.put(position, size, size, coverage);
        cache.put(key, position);
        return position;
    }

    private static float[] ringCoverage(int radius, int thickness) {
        float[] out = new float[radius * radius];
        float inner = Math.max(0, radius - thickness);
        for (int y = 0; y < radius; y++) {
            for (int x = 0; x < radius; x++) {
                float distance = (float) Math.hypot(radius - x - 0.5, radius - y - 0.5);
                float outer = clamp(radius - distance + 0.5f);
                out[y * radius + x] = inner > 0 ? outer - clamp(inner - distance + 0.5f) : outer;
            }
        }
        return out;
    }

    private static float[] shadowTile(int radius, int blur) {
        int tile = radius + blur * 2, grid = tile + blur;
        float[] shape = new float[grid * grid];
        for (int y = 0; y < grid; y++) {
            for (int x = 0; x < grid; x++) {
                float value = 0;
                if (x >= blur && y >= blur) {
                    value = 1;
                    if (x < blur + radius && y < blur + radius) {
                        float distance = (float) Math.hypot(blur + radius - x - 0.5, blur + radius - y - 0.5);
                        value = clamp(radius - distance + 0.5f);
                    }
                }
                shape[y * grid + x] = value;
            }
        }
        float[] kernel = kernel(blur);
        float[] horizontal = new float[grid * grid];
        for (int y = 0; y < grid; y++) {
            for (int x = 0; x < grid; x++) {
                float sum = 0;
                for (int k = -blur; k <= blur; k++) {
                    int sx = x + k;
                    if (sx >= 0) { sum += kernel[k + blur] * shape[y * grid + Math.min(sx, grid - 1)]; }
                }
                horizontal[y * grid + x] = sum;
            }
        }
        float[] out = new float[tile * tile];
        for (int y = 0; y < tile; y++) {
            for (int x = 0; x < tile; x++) {
                float sum = 0;
                for (int k = -blur; k <= blur; k++) {
                    int sy = y + k;
                    if (sy >= 0) { sum += kernel[k + blur] * horizontal[Math.min(sy, grid - 1) * grid + x]; }
                }
                out[y * tile + x] = sum;
            }
        }
        return out;
    }

    private static float[] kernel(int blur) {
        float[] kernel = new float[blur * 2 + 1];
        float sigma = Math.max(0.5f, blur / 3f), total = 0;
        for (int i = 0; i < kernel.length; i++) {
            int d = i - blur;
            kernel[i] = (float) Math.exp(-d * d / (2 * sigma * sigma));
            total += kernel[i];
        }
        for (int i = 0; i < kernel.length; i++) { kernel[i] /= total; }
        return kernel;
    }

    private static float clamp(float value) { return value < 0 ? 0 : Math.min(1, value); }
}
