package dev.agility.bridge;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;

final class GameCompat {
    private GameCompat() {}

    static Screen screen() { return Minecraft.getInstance().gui.screen(); }

    static boolean hudHidden() { return Minecraft.getInstance().gui.hud.isHidden(); }

    static boolean keyDown(int key) {
        int code = KeyCodes.toSdl(key);
        return code >= 0 && InputConstants.isKeyDown(code);
    }

    static int key(KeyEvent event) { return KeyCodes.toGlfw(event.key()); }

    static int scancode(KeyEvent event) { return event.keycode(); }

    static int action(int action) { return KeyCodes.action(action); }

    static int modifiers(KeyEvent event) { return KeyCodes.modifiers(event.modifiers()); }
}
