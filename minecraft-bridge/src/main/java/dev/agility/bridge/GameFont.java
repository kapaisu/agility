package dev.agility.bridge;

import dev.agility.api.ui.Font;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

final class GameFont implements Font {
    private static final Face[] BUILT_IN = new Face[Weight.values().length];
    final Face face;
    private final float size;

    GameFont(Face face, float size) {
        if (!(size > 0) || size > 512) { throw new IllegalArgumentException("Font size must be above 0 and at most 512"); }
        this.face = face;
        this.size = size;
    }

    static GameFont builtIn(Weight weight, float size) {
        Face face = BUILT_IN[weight.ordinal()];
        if (face == null) {
            String name = switch (weight) {
                case REGULAR -> "Regular";
                case MEDIUM -> "Medium";
                case SEMIBOLD -> "SemiBold";
                case BOLD -> "Bold";
            };
            InputStream input = GameFont.class.getResourceAsStream("/dev/agility/fonts/Inter-" + name + ".ttf");
            if (input == null) { throw new IllegalStateException("Agility's built-in font is missing from the loader"); }
            try { face = BUILT_IN[weight.ordinal()] = Face.load(input); }
            catch (IOException exception) { throw new UncheckedIOException(exception); }
        }
        return new GameFont(face, size);
    }

    float units() { return face.unitsPerPixelEm * size; }

    @Override public float size() { return size; }
    @Override public float ascent() { return face.ascent * units(); }
    @Override public float lineHeight() { return (face.ascent - face.descent + face.lineGap) * units(); }
    @Override public Font sized(float size) { return size == this.size ? this : new GameFont(face, size); }

    @Override public float width(String text) {
        int total = 0, previous = 0;
        for (int i = 0; i < text.length();) {
            int codepoint = text.codePointAt(i);
            total += face.advance(codepoint) + face.kerning(previous, codepoint);
            previous = codepoint;
            i += Character.charCount(codepoint);
        }
        return total * units();
    }

    @Override public int fit(String text, float maxWidth) {
        float limit = maxWidth / units();
        int total = 0, previous = 0;
        for (int i = 0; i < text.length();) {
            int codepoint = text.codePointAt(i);
            total += face.advance(codepoint) + face.kerning(previous, codepoint);
            if (total > limit) { return i; }
            previous = codepoint;
            i += Character.charCount(codepoint);
        }
        return text.length();
    }
}
