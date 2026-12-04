package dev.agility.bridge;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;

final class GameCompat {
    private GameCompat() {}

    static Screen screen() { return Minecraft.getInstance().gui.screen(); }

    static boolean hudHidden() { return Minecraft.getInstance().gui.hud.isHidden(); }

    static boolean keyDown(int key) {
        return key >= 32 && key <= GLFW.GLFW_KEY_LAST && InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), key);
    }

    static int key(KeyEvent event) { return event.key(); }

    static int scancode(KeyEvent event) { return event.scancode(); }

    static int action(int action) { return action; }

    static int modifiers(KeyEvent event) { return event.modifiers(); }
}
