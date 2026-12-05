package dev.agility.bridge;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;

final class Face {
    private static final int DIRECT = 0x500;
    private static final int ASCII = 95;
    final int ascent;
    final int descent;
    final int lineGap;
    final float unitsPerPixelEm;
    private final ByteBuffer data;
    private final STBTTFontinfo info = STBTTFontinfo.create();
    private final int[] directGlyphs = new int[DIRECT];
    private final int[] directAdvances = new int[DIRECT];
    private final IntTable glyphs = new IntTable(64);
    private final IntTable advances = new IntTable(64);
    private final short[] asciiKerning = new short[ASCII * ASCII];
    private final IntTable sizeIndex = new IntTable(8);
    private final List<Glyphs> sizes = new ArrayList<>();
    private final int[] a = new int[1], b = new int[1], c = new int[1];

    Face(byte[] bytes) {
        data = ByteBuffer.allocateDirect(bytes.length).put(bytes).flip();
        int offset = STBTruetype.stbtt_GetFontOffsetForIndex(data, 0);
        if (offset < 0 || !STBTruetype.stbtt_InitFont(info, data, offset)) {
            throw new IllegalArgumentException("Not a TrueType font");
        }
        STBTruetype.stbtt_GetFontVMetrics(info, a, b, c);
        ascent = a[0];
        descent = b[0];
        lineGap = c[0];
        unitsPerPixelEm = STBTruetype.stbtt_ScaleForMappingEmToPixels(info, 1);
        Arrays.fill(directGlyphs, -1);
        Arrays.fill(asciiKerning, Short.MIN_VALUE);
    }

    static Face load(InputStream input) throws IOException {
        try (input) { return new Face(input.readAllBytes()); }
    }

    int glyph(int codepoint) {
        if (codepoint < DIRECT) {
            int glyph = directGlyphs[codepoint];
            if (glyph < 0) { glyph = directGlyphs[codepoint] = STBTruetype.stbtt_FindGlyphIndex(info, codepoint); }
            return glyph;
        }
        int glyph = glyphs.get(codepoint);
        if (glyph < 0) {
            glyph = STBTruetype.stbtt_FindGlyphIndex(info, codepoint);
            glyphs.put(codepoint, glyph);
        }
        return glyph;
    }

    int advance(int codepoint) {
        if (codepoint < DIRECT) {
            int advance = directAdvances[codepoint];
            if (advance == 0) { advance = directAdvances[codepoint] = measure(glyph(codepoint)) + 1; }
            return advance - 1;
        }
        int advance = advances.get(codepoint);
        if (advance < 0) {
            advance = measure(glyph(codepoint));
            advances.put(codepoint, advance);
        }
        return advance;
    }

    int kerning(int previous, int codepoint) {
        if (previous < 32 || codepoint < 32) { return 0; }
        if (previous < 32 + ASCII && codepoint < 32 + ASCII) {
            int slot = (previous - 32) * ASCII + codepoint - 32;
            short kern = asciiKerning[slot];
            if (kern == Short.MIN_VALUE) { kern = asciiKerning[slot] = (short) kern(previous, codepoint); }
            return kern;
        }
        return kern(previous, codepoint);
    }

    Glyphs glyphs(float pixelSize) {
        int key = Math.round(pixelSize * 8);
        int index = sizeIndex.get(key);
        if (index >= 0) { return sizes.get(index); }
        Glyphs created = new Glyphs(this, info, key / 8f);
        sizeIndex.put(key, sizes.size());
        sizes.add(created);
        return created;
    }

    private int kern(int previous, int codepoint) {
        return STBTruetype.stbtt_GetGlyphKernAdvance(info, glyph(previous), glyph(codepoint));
    }

    private int measure(int glyph) {
        STBTruetype.stbtt_GetGlyphHMetrics(info, glyph, a, b);
        return Math.max(0, a[0]);
    }
}
