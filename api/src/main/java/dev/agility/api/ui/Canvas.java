package dev.agility.api.ui;

public interface Canvas {
    int width();
    int height();
    void fill(int x, int y, int width, int height, int argb);
    void roundedRect(int x, int y, int width, int height, int radius, int argb);
    void text(String text, int x, int y, int argb);
    int textWidth(String text);
    default void item(dev.agility.api.ItemView item, int x, int y) {}
    default void picture(Picture picture, int x, int y, int width, int height) {
        picture(picture, x, y, width, height, 0, 0, picture.width(), picture.height());
    }
    default void picture(Picture picture, int x, int y, int width, int height, int sourceX, int sourceY, int sourceWidth, int sourceHeight) {}

    default void centeredText(String text, int centerX, int y, int argb) {
        text(text, centerX - textWidth(text) / 2, y, argb);
    }

    default float scale() { return 1; }

    default void rect(float x, float y, float width, float height, float radius, int argb) {
        roundedRect(Math.round(x), Math.round(y), Math.round(width), Math.round(height), Math.round(radius), argb);
    }

    default void rect(float x, float y, float width, float height, float topLeft, float topRight, float bottomRight, float bottomLeft, int argb) {
        rect(x, y, width, height, Math.min(Math.min(topLeft, topRight), Math.min(bottomRight, bottomLeft)), argb);
    }

    default void outline(float x, float y, float width, float height, float radius, float thickness, int argb) {}

    default void circle(float centerX, float centerY, float radius, int argb) {
        rect(centerX - radius, centerY - radius, radius * 2, radius * 2, radius, argb);
    }

    default void shadow(float x, float y, float width, float height, float radius, float blur, int argb) {}

    default void text(Font font, String text, float x, float y, int argb) {
        text(text, Math.round(x), Math.round(y), argb);
    }

    default void centeredText(Font font, String text, float centerX, float y, int argb) {
        text(font, text, centerX - font.width(text) / 2, y, argb);
    }

    default void picture(Picture picture, float x, float y, float width, float height) {
        picture(picture, Math.round(x), Math.round(y), Math.round(width), Math.round(height));
    }

    default void push() {}
    default void pop() {}
    default void translate(float x, float y) {}
    default void opacity(float alpha) {}
    default void clip(float x, float y, float width, float height) {}
}
