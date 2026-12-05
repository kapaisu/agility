package dev.agility.api;

import dev.agility.api.ui.Bitmap;
import dev.agility.api.ui.ClientScreen;
import dev.agility.api.ui.Font;
import dev.agility.api.ui.Picture;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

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

    default CompletableFuture<Optional<Path>> pickImage() { return CompletableFuture.completedFuture(Optional.empty()); }
    default Bitmap readImage(Path file) throws IOException { throw unavailable("Image decoding"); }
    default Bitmap readImage(byte[] data) throws IOException { throw unavailable("Image decoding from memory", "0.4.0"); }
    default Picture picture(Bitmap bitmap) { throw unavailable("Pictures"); }

    default Font font(float size) { return font(Font.Weight.REGULAR, size); }
    default Font font(Font.Weight weight, float size) { throw unavailable("Fonts", "0.4.0"); }
    default Font font(byte[] trueType, float size) { throw unavailable("Fonts", "0.4.0"); }

    default double mouseX() { return 0; }
    default double mouseY() { return 0; }

    default void setCape(Bitmap cape) { throw unavailable("Capes"); }
    default void clearCape() {}

    private static UnsupportedOperationException unavailable(String feature) { return unavailable(feature, "0.3.0"); }

    private static UnsupportedOperationException unavailable(String feature, String version) {
        return new UnsupportedOperationException(feature + " needs Agility " + version + " or newer");
    }
}
