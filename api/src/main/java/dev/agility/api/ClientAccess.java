package dev.agility.api;

import dev.agility.api.ui.Bitmap;
import dev.agility.api.ui.ClientScreen;
import dev.agility.api.ui.Picture;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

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
    default PlayerStatus status() { return PlayerStatus.EMPTY; }
    default WorldInfo world() { return WorldInfo.EMPTY; }
    default Path gameDirectory() { throw unavailable("Game directory"); }

    default void chat(String message) { throw unavailable("Chat"); }
    default void sendChat(String message) { throw unavailable("Chat"); }
    default void sendCommand(String command) { throw unavailable("Commands"); }
    default String clipboard() { return ""; }
    default void setClipboard(String text) { throw unavailable("Clipboard"); }
    default void playSound(String id, float volume, float pitch) { throw unavailable("Sounds"); }

    /** Opens the system file picker for PNG, JPEG, GIF, BMP or TGA images. Completes with empty when cancelled. */
    default CompletableFuture<Optional<Path>> pickImage() { return CompletableFuture.completedFuture(Optional.empty()); }
    default Bitmap readImage(Path file) throws IOException { throw unavailable("Image decoding"); }
    default Picture picture(Bitmap bitmap) { throw unavailable("Pictures"); }

    /** Replaces the local player's cape. Only this player sees it. A 64x32 layout scaled to any size works. */
    default void setCape(Bitmap cape) { throw unavailable("Capes"); }
    default void clearCape() {}

    private static UnsupportedOperationException unavailable(String feature) {
        return new UnsupportedOperationException(feature + " needs Agility 0.3.0 or newer");
    }
}
