package dev.agility.api.ui;

public interface ClientScreen {
    String title();
    void render(Canvas canvas, int mouseX, int mouseY, float delta);
    default boolean mouseClicked(double x, double y, int button) { return false; }
    default boolean mouseDragged(double x, double y, int button, double deltaX, double deltaY) { return false; }
    default boolean mouseReleased(double x, double y, int button) { return false; }
    default boolean keyPressed(int key, int scancode, int modifiers) { return false; }
    default boolean mouseScrolled(double x, double y, double amount) { return false; }
    default boolean charTyped(int codepoint) { return false; }
    default void closed() {}

    default void layout(int width, int height) {}
    default void mouseMoved(double x, double y) {}
    default boolean keyReleased(int key, int scancode, int modifiers) { return false; }
    default boolean pausesGame() { return false; }
    default boolean closesOnEscape() { return true; }
}
