package dev.agility.bridge;

import java.nio.ByteBuffer;
import java.util.Arrays;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;

final class Glyphs {
    static final int PHASES = 3;
    final float scale;
    private final Face face;
    private final STBTTFontinfo info;
    private final IntTable index = new IntTable(128);
    private int[] position = new int[64], width = new int[64], height = new int[64], left = new int[64], top = new int[64];
    private int count;
    private int generation = -1;
    private final int[] x0 = new int[1], y0 = new int[1], x1 = new int[1], y1 = new int[1];
    private static ByteBuffer scratch = ByteBuffer.allocateDirect(64 * 64);

    Glyphs(Face face, STBTTFontinfo info, float pixelSize) {
        this.face = face;
        this.info = info;
        this.scale = face.unitsPerPixelEm * pixelSize;
    }

    int find(Atlas atlas, int codepoint, int phase) {
        if (generation != atlas.generation) {
            index.clear();
            count = 0;
            generation = atlas.generation;
        }
        int key = codepoint * PHASES + phase;
        int id = index.get(key);
        if (id >= 0) { return id; }
        id = rasterize(atlas, face.glyph(codepoint), phase / (float) PHASES);
        if (id >= 0) { index.put(key, id); }
        return id;
    }

    int position(int id) { return position[id]; }
    int width(int id) { return width[id]; }
    int height(int id) { return height[id]; }
    int left(int id) { return left[id]; }
    int top(int id) { return top[id]; }

    private int rasterize(Atlas atlas, int glyph, float shift) {
        STBTruetype.stbtt_GetGlyphBitmapBoxSubpixel(info, glyph, scale, scale, shift, 0, x0, y0, x1, y1);
        int w = x1[0] - x0[0], h = y1[0] - y0[0], at = 0;
        if (w > 0 && h > 0) {
            at = atlas.allocate(w, h);
            if (at < 0) { return -1; }
            if (scratch.capacity() < w * h) { scratch = ByteBuffer.allocateDirect(Integer.highestOneBit(w * h) << 1); }
            scratch.clear();
            STBTruetype.stbtt_MakeGlyphBitmapSubpixel(info, scratch, w, h, w, scale, scale, shift, 0, glyph);
            int ax = at >>> 16, ay = at & 0xffff;
            for (int row = 0; row < h; row++) {
                int target = (ay + row) * Atlas.SIZE + ax, source = row * w;
                for (int column = 0; column < w; column++) { atlas.alpha[target + column] = scratch.get(source + column); }
            }
            atlas.dirty(ax, ay, w, h);
        }
        if (count == position.length) {
            int size = count * 2;
            position = Arrays.copyOf(position, size); width = Arrays.copyOf(width, size); height = Arrays.copyOf(height, size);
            left = Arrays.copyOf(left, size); top = Arrays.copyOf(top, size);
        }
        position[count] = at;
        width[count] = Math.max(0, w);
        height[count] = Math.max(0, h);
        left[count] = x0[0];
        top[count] = y0[0];
        return count++;
    }
}
