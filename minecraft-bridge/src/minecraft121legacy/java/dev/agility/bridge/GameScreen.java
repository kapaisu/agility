package dev.agility.bridge;

import dev.agility.api.ui.ClientScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Thin host adapter only. Agility owns every visible widget and its interaction rules. */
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
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { Minecraft.getInstance().setScreen(previous); }
    @Override public void removed() { delegate.closed(); }

    @Override public boolean keyPressed(int key, int scanCode, int modifiers) {
        return delegate.keyPressed(key, scanCode, modifiers) || super.keyPressed(key, scanCode, modifiers);
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        return delegate.mouseClicked(x, y, button);
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        return delegate.mouseReleased(x, y, button);
    }

    @Override public boolean mouseDragged(double x, double y, int button, double deltaX, double deltaY) {
        return delegate.mouseDragged(x, y, button, deltaX, deltaY);
    }
}
