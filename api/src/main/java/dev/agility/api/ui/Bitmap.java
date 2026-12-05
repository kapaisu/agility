package dev.agility.api.ui;

import java.util.Arrays;

/** An immutable image in ARGB pixels, row by row from the top left. */
public final class Bitmap {
    private final int width;
    private final int height;
    private final int[] argb;

    public Bitmap(int width, int height, int[] argb) {
        if (width <= 0 || height <= 0 || width > 8192 || height > 8192) { throw new IllegalArgumentException("Bitmap size must be 1 to 8192"); }
        if (argb.length != width * height) { throw new IllegalArgumentException("Expected " + width * height + " pixels, got " + argb.length); }
        this.width = width;
        this.height = height;
        this.argb = argb.clone();
    }

    public static Bitmap filled(int width, int height, int argb) {
        int[] pixels = new int[width * height];
        Arrays.fill(pixels, argb);
        return new Bitmap(width, height, pixels);
    }

    public int width() { return width; }
    public int height() { return height; }
    public int pixel(int x, int y) { return argb[y * width + x]; }
    public int[] pixels() { return argb.clone(); }

    public Bitmap crop(int x, int y, int cropWidth, int cropHeight) {
        if (x < 0 || y < 0 || cropWidth <= 0 || cropHeight <= 0 || x + cropWidth > width || y + cropHeight > height) {
            throw new IllegalArgumentException("Crop is outside the bitmap");
        }
        int[] out = new int[cropWidth * cropHeight];
        for (int row = 0; row < cropHeight; row++) { System.arraycopy(argb, (y + row) * width + x, out, row * cropWidth, cropWidth); }
        return new Bitmap(cropWidth, cropHeight, out);
    }

    public Bitmap scaled(int newWidth, int newHeight) {
        int[] out = new int[newWidth * newHeight];
        double sx = (double) width / newWidth, sy = (double) height / newHeight;
        for (int y = 0; y < newHeight; y++) {
            int y0 = (int) (y * sy), y1 = Math.max(y0 + 1, (int) Math.ceil((y + 1) * sy));
            for (int x = 0; x < newWidth; x++) {
                int x0 = (int) (x * sx), x1 = Math.max(x0 + 1, (int) Math.ceil((x + 1) * sx));
                long a = 0, r = 0, g = 0, b = 0;
                int n = 0;
                for (int yy = y0; yy < Math.min(y1, height); yy++) {
                    for (int xx = x0; xx < Math.min(x1, width); xx++) {
                        int p = argb[yy * width + xx];
                        int alpha = p >>> 24;
                        a += alpha;
                        r += ((p >> 16) & 255) * alpha;
                        g += ((p >> 8) & 255) * alpha;
                        b += (p & 255) * alpha;
                        n++;
                    }
                }
                out[y * newWidth + x] = a == 0 ? 0 : (int) (a / n) << 24 | (int) (r / a) << 16 | (int) (g / a) << 8 | (int) (b / a);
            }
        }
        return new Bitmap(newWidth, newHeight, out);
    }

    public Bitmap draw(Bitmap source, int x, int y) {
        int[] out = argb.clone();
        for (int row = 0; row < source.height; row++) {
            int ty = y + row;
            if (ty < 0 || ty >= height) { continue; }
            for (int column = 0; column < source.width; column++) {
                int tx = x + column;
                if (tx >= 0 && tx < width) { out[ty * width + tx] = source.argb[row * source.width + column]; }
            }
        }
        return new Bitmap(width, height, out);
    }
}
