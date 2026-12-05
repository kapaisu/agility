package dev.agility.api.ui;

/** Agility's immediate-mode drawing surface. Coordinates use Minecraft's scaled GUI units. */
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
}
