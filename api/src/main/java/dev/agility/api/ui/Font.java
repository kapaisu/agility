package dev.agility.api.ui;

public interface Font {
    enum Weight { REGULAR, MEDIUM, SEMIBOLD, BOLD }

    float size();

    float width(String text);

    float ascent();

    float lineHeight();

    int fit(String text, float maxWidth);

    Font sized(float size);
}
