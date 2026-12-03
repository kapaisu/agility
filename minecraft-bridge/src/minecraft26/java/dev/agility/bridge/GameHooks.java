package dev.agility.bridge;

import dev.agility.loader.Branding;
import dev.agility.loader.ClientHooks;
import dev.agility.loader.InputCodes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;

/** Typed injection endpoints, reobfuscated at build time using official Mojang mappings. */
public final class GameHooks {
    private static final GameCanvas HUD = new GameCanvas();
    private GameHooks() {}

    public static boolean key(KeyEvent event, int action) {
        return ClientHooks.key(InputCodes.toApi(event.key()), event.key(), InputCodes.action(action), InputCodes.modifiers(event.modifiers()));
    }

    public static void beginHud(GuiGraphicsExtractor graphics) { HUD.begin(graphics); }

    public static void hud() {
        try {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null || minecraft.gui.screen() != null || minecraft.gui.hud.isHidden()) { return; }
            ClientHooks.hud(HUD);
        }
        finally { HUD.end(); }
    }

    public static void version(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
        graphics.text(font, Branding.versionLabel(text), x, y, color);
    }

    public static boolean packet(Object connection, Object packet, boolean outbound) {
        return ((Connection) connection).getReceiving() == PacketFlow.CLIENTBOUND
                && ClientHooks.packet(connection, packet, outbound);
    }
}
