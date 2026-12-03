package dev.agility.bridge;

import dev.agility.api.ui.ClientScreen;
import dev.agility.loader.InputCodes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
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

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        canvas.begin(graphics);
        try { delegate.render(canvas, mouseX, mouseY, delta); }
        finally { canvas.end(); }
    }

    @Override public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {}
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { Minecraft.getInstance().gui.setScreen(previous); }
    @Override public void removed() { delegate.closed(); }

    @Override public boolean keyPressed(KeyEvent event) {
        return delegate.keyPressed(InputCodes.toApi(event.key()), event.key(), InputCodes.modifiers(event.modifiers())) || super.keyPressed(event);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        return delegate.mouseClicked(event.x(), event.y(), InputCodes.mouseToApi(event.button()));
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        return delegate.mouseReleased(event.x(), event.y(), InputCodes.mouseToApi(event.button()));
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        return delegate.mouseDragged(event.x(), event.y(), InputCodes.mouseToApi(event.button()), deltaX, deltaY);
    }
}
