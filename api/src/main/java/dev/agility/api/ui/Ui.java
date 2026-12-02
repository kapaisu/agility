package dev.agility.api.ui;

/** Small Agility widget toolkit: neutral filled surfaces, no accent strips, separators or borders. */
public final class Ui {
    public static final int TEXT = 0xfff4f4f5;
    public static final int MUTED = 0xff9c9fa8;
    public static final int PANEL = 0xf51b1d22;
    public static final int SURFACE = 0xff272a31;
    public static final int HOVER = 0xff343840;

    private Ui() {}

    public static boolean contains(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    public static void button(Canvas canvas, String text, int x, int y, int width, int height, boolean hovered) {
        canvas.roundedRect(x, y, width, height, 7, hovered ? HOVER : SURFACE);
        canvas.centeredText(text, x + width / 2, y + (height - 9) / 2, TEXT);
    }

    public static void toggle(Canvas canvas, int x, int y, boolean on) {
        canvas.roundedRect(x, y, 28, 14, 7, on ? 0xffe4e4e7 : 0xff454851);
        canvas.roundedRect(x + (on ? 16 : 2), y + 2, 10, 10, 5, on ? 0xff292c33 : 0xffa6a8af);
    }
}
