package dev.agility.bridge;

import dev.agility.loader.Branding;
import dev.agility.loader.ClientHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;

/** Typed injection endpoints, reobfuscated at build time using official Mojang mappings. */
public final class GameHooks {
    private static final GameCanvas HUD = new GameCanvas();
    private GameHooks() {}

    public static boolean key(long window, int key, int scanCode, int action, int modifiers) {
        return ClientHooks.key(key, scanCode, action, modifiers);
    }

    public static void beginHud(GuiGraphics graphics) { HUD.begin(graphics); }

    public static void hud() {
        try {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null || minecraft.screen != null || minecraft.options.hideGui) { return; }
            ClientHooks.hud(HUD);
        }
        finally { HUD.end(); }
    }

    public static int version(GuiGraphics graphics, Font font, String text, int x, int y, int color) {
        return graphics.drawString(font, Branding.versionLabel(text), x, y, color);
    }

    public static boolean packet(Object connection, Object packet, boolean outbound) {
        return ((Connection) connection).getReceiving() == PacketFlow.CLIENTBOUND
                && ClientHooks.packet(connection, packet, outbound);
    }
}
