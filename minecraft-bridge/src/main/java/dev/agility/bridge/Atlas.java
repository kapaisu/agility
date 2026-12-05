package dev.agility.bridge;

import java.util.Arrays;

final class Atlas {
    static final int SIZE = 1024;
    static final int WHITE = 1;
    private static final int PADDING = 1;
    final byte[] alpha = new byte[SIZE * SIZE];
    int generation;
    int dirtyX0, dirtyY0, dirtyX1, dirtyY1;
    private int shelfX, shelfY, shelfHeight;
    private boolean resetPending;

    Atlas() { reset(); }

    void reset() {
        Arrays.fill(alpha, (byte) 0);
        generation++;
        resetPending = false;
        shelfX = shelfY = shelfHeight = 0;
        for (int y = 0; y < 3; y++) { Arrays.fill(alpha, y * SIZE, y * SIZE + 3, (byte) 255); }
        shelfX = 3 + PADDING;
        shelfHeight = 3;
        dirty(0, 0, SIZE, SIZE);
    }

    void resetIfFull() { if (resetPending) { reset(); } }

    int allocate(int width, int height) {
        if (width > SIZE || height > SIZE) { return -1; }
        if (shelfX + width > SIZE) {
            shelfY += shelfHeight + PADDING;
            shelfX = 0;
            shelfHeight = 0;
        }
        if (shelfY + height > SIZE) {
            resetPending = true;
            return -1;
        }
        int position = shelfX << 16 | shelfY;
        shelfX += width + PADDING;
        shelfHeight = Math.max(shelfHeight, height);
        return position;
    }

    void dirty(int x, int y, int width, int height) {
        if (dirtyX1 <= dirtyX0) {
            dirtyX0 = x; dirtyY0 = y; dirtyX1 = x + width; dirtyY1 = y + height;
            return;
        }
        dirtyX0 = Math.min(dirtyX0, x);
        dirtyY0 = Math.min(dirtyY0, y);
        dirtyX1 = Math.max(dirtyX1, x + width);
        dirtyY1 = Math.max(dirtyY1, y + height);
    }

    boolean dirty() { return dirtyX1 > dirtyX0; }
    void clean() { dirtyX0 = dirtyY0 = dirtyX1 = dirtyY1 = 0; }

    void put(int position, int width, int height, float[] coverage) {
        int x0 = position >>> 16, y0 = position & 0xffff;
        for (int y = 0; y < height; y++) {
            int row = (y0 + y) * SIZE + x0, source = y * width;
            for (int x = 0; x < width; x++) {
                alpha[row + x] = (byte) Math.round(Math.max(0, Math.min(1, coverage[source + x])) * 255);
            }
        }
        dirty(x0, y0, width, height);
    }
}
