package dev.agility.bridge;

import dev.agility.api.ui.ClientScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class GameScreen extends Screen {
    final ClientScreen delegate;
    final Screen previous;
    private final GameCanvas canvas = new GameCanvas();

    GameScreen(ClientScreen delegate, Screen previous) {
        super(Component.literal(delegate.title()));
        this.delegate = delegate;
        this.previous = previous;
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        canvas.begin(graphics);
        try { delegate.render(canvas, mouseX, mouseY, delta); }
        finally { canvas.end(); }
    }

    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {}
    @Override public boolean isPauseScreen() { return delegate.pausesGame(); }
    @Override public boolean shouldCloseOnEsc() { return delegate.closesOnEscape(); }
    @Override protected void init() { delegate.layout(width, height); }
    @Override public void mouseMoved(double x, double y) { delegate.mouseMoved(x, y); }
    @Override public void onClose() { Minecraft.getInstance().setScreen(previous); }
    @Override public void removed() { delegate.closed(); }

    @Override public boolean keyPressed(int key, int scancode, int modifiers) {
        return delegate.keyPressed(key, scancode, modifiers) || super.keyPressed(key, scancode, modifiers);
    }

    @Override public boolean keyReleased(int key, int scancode, int modifiers) {
        return delegate.keyReleased(key, scancode, modifiers) || super.keyReleased(key, scancode, modifiers);
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        return delegate.mouseClicked(x, y, button);
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        return delegate.mouseReleased(x, y, button);
    }

    @Override public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        return delegate.mouseScrolled(x, y, scrollY);
    }

    @Override public boolean charTyped(char character, int modifiers) { return delegate.charTyped(character); }

    @Override public boolean mouseDragged(double x, double y, int button, double deltaX, double deltaY) {
        return delegate.mouseDragged(x, y, button, deltaX, deltaY);
    }
}
