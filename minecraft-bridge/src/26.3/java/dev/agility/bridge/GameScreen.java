package dev.agility.bridge;

import dev.agility.api.ui.ClientScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.MouseButtonEvent;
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

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        canvas.begin(graphics);
        try { delegate.render(canvas, mouseX, mouseY, delta); }
        finally { canvas.end(); }
    }

    @Override public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {}
    @Override public boolean isPauseScreen() { return delegate.pausesGame(); }
    @Override public boolean shouldCloseOnEsc() { return delegate.closesOnEscape(); }
    @Override protected void init() { delegate.layout(width, height); }
    @Override public void mouseMoved(double x, double y) { delegate.mouseMoved(x, y); }
    @Override public void onClose() { Minecraft.getInstance().setScreenAndShow(previous); }
    @Override public void removed() { delegate.closed(); }

    @Override public boolean keyPressed(KeyEvent event) {
        return delegate.keyPressed(GameCompat.key(event), GameCompat.scancode(event), GameCompat.modifiers(event)) || super.keyPressed(event);
    }

    @Override public boolean keyReleased(KeyEvent event) {
        return delegate.keyReleased(GameCompat.key(event), GameCompat.scancode(event), GameCompat.modifiers(event)) || super.keyReleased(event);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        return delegate.mouseClicked(event.x(), event.y(), event.button());
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        return delegate.mouseReleased(event.x(), event.y(), event.button());
    }

    @Override public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        return delegate.mouseScrolled(x, y, scrollY);
    }

    @Override public boolean charTyped(CharacterEvent event) { return delegate.charTyped(event.codepoint()); }

    @Override public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        return delegate.mouseDragged(event.x(), event.y(), event.button(), deltaX, deltaY);
    }
}
