package dev.agility.api.ui;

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

    public static boolean contains(double mouseX, double mouseY, float x, float y, float width, float height) {
        return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    public static void button(Canvas canvas, String text, int x, int y, int width, int height, boolean hovered) {
        canvas.rect(x, y, width, height, 7, hovered ? HOVER : SURFACE);
        canvas.centeredText(text, x + width / 2, y + (height - 9) / 2, TEXT);
    }

    public static void button(Canvas canvas, Font font, String text, float x, float y, float width, float height, float hover) {
        canvas.rect(x, y, width, height, Math.min(8, height / 2), Colors.mix(SURFACE, HOVER, hover));
        canvas.centeredText(font, text, x + width / 2, y + (height - font.lineHeight()) / 2, TEXT);
    }

    public static void toggle(Canvas canvas, int x, int y, boolean on) { toggle(canvas, x, (float) y, on ? 1 : 0); }

    public static void toggle(Canvas canvas, float x, float y, float progress) {
        canvas.rect(x, y, 28, 14, 7, Colors.mix(0xff5a5d66, 0xffe4e4e7, progress));
        canvas.circle(x + 7 + 14 * progress, y + 7, 5, 0xff1d1f24);
    }
}
