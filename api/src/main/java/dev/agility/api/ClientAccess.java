package dev.agility.api;

import dev.agility.api.ui.ClientScreen;

/** Client-thread access to the game, without exposing Minecraft classes to native mods. */
@dev.agility.api.thread.ThreadConfined(dev.agility.api.thread.CallbackThread.Domain.CLIENT)
public interface ClientAccess {
    int fps();
    boolean inWorld();
    boolean screenOpen();
    boolean isCurrentScreen(ClientScreen screen);
    boolean keyDown(int key);
    boolean mouseDown(int button);
    void openScreen(ClientScreen screen);
    void closeScreen();
    default PlayerSnapshot player() { return PlayerSnapshot.EMPTY; }
    default ItemView armor(ArmorSlot slot) { return ItemView.EMPTY; }
}
