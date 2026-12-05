package dev.agility.bridge;

import dev.agility.api.ClientAccess;
import dev.agility.api.PlayerStatus;
import dev.agility.api.WorldInfo;
import dev.agility.api.ui.Bitmap;
import dev.agility.api.ui.Font;
import dev.agility.api.ui.Picture;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import dev.agility.api.ArmorSlot;
import dev.agility.api.ItemView;
import dev.agility.api.PlayerSnapshot;
import dev.agility.api.ui.ClientScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;

public final class GameClient implements ClientAccess {
    private final Minecraft minecraft = Minecraft.getInstance();

    public GameClient() { checkThread(); }

    private void checkThread() {
        if (!minecraft.isSameThread()) { throw new IllegalStateException("Minecraft client access requires the client thread"); }
    }

    @Override public int fps() { checkThread(); return minecraft.getFps(); }
    @Override public boolean inWorld() { checkThread(); return minecraft.level != null && minecraft.player != null; }
    @Override public boolean screenOpen() { checkThread(); return GameCompat.screen() != null; }
    @Override public boolean isCurrentScreen(ClientScreen screen) {
        checkThread();
        return GameCompat.screen() instanceof GameScreen bridge && bridge.delegate == screen;
    }

    @Override public boolean keyDown(int key) {
        checkThread();
        return GameCompat.keyDown(key);
    }

    @Override public boolean mouseDown(int button) {
        checkThread();
        return switch (button) {
            case 0 -> minecraft.mouseHandler.isLeftPressed();
            case 1 -> minecraft.mouseHandler.isRightPressed();
            case 2 -> minecraft.mouseHandler.isMiddlePressed();
            default -> false;
        };
    }

    @Override public void openScreen(ClientScreen screen) {
        checkThread();
        Screen current = GameCompat.screen();
        Screen previous = current instanceof GameScreen bridge ? bridge.previous : current;
        minecraft.setScreenAndShow(new GameScreen(screen, previous));
    }

    @Override public void closeScreen() {
        checkThread();
        if (GameCompat.screen() instanceof GameScreen bridge) { minecraft.setScreenAndShow(bridge.previous); }
    }

    @Override public PlayerSnapshot player() {
        checkThread();
        var player = minecraft.player;
        if (player == null || minecraft.level == null) { return PlayerSnapshot.EMPTY; }
        var connection = minecraft.getConnection();
        var info = connection == null ? null : connection.getPlayerInfo(player.getUUID());
        return new PlayerSnapshot(true, player.getX(), player.getY(), player.getZ(),
                player.getDeltaMovement().horizontalDistance() * 20, info == null ? -1 : info.getLatency(), player.isSprinting());
    }

    @Override public ItemView armor(ArmorSlot slot) {
        checkThread();
        if (minecraft.player == null) { return ItemView.EMPTY; }
        EquipmentSlot target = switch (slot) {
            case HEAD -> EquipmentSlot.HEAD;
            case CHEST -> EquipmentSlot.CHEST;
            case LEGS -> EquipmentSlot.LEGS;
            case FEET -> EquipmentSlot.FEET;
        };
        var stack = minecraft.player.getItemBySlot(target);
        return stack.isEmpty() ? ItemView.EMPTY : new ItemView(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),
                stack.getHoverName().getString(), stack.getCount(), stack.getDamageValue(), stack.getMaxDamage());
    }

    @Override public PlayerStatus status() { checkThread(); return GameFeatures.status(); }
    @Override public WorldInfo world() { checkThread(); return GameFeatures.world(); }
    @Override public Path gameDirectory() { return GameFeatures.gameDirectory(); }
    @Override public void chat(String message) { checkThread(); GameFeatures.chat(message); }
    @Override public void sendChat(String message) { checkThread(); GameFeatures.sendChat(message); }
    @Override public void sendCommand(String command) { checkThread(); GameFeatures.sendCommand(command); }
    @Override public String clipboard() { checkThread(); return GameFeatures.clipboard(); }
    @Override public void setClipboard(String text) { checkThread(); GameFeatures.setClipboard(text); }
    @Override public void playSound(String id, float volume, float pitch) { checkThread(); GameFeatures.playSound(id, volume, pitch); }
    @Override public CompletableFuture<Optional<Path>> pickImage() { checkThread(); return FilePicker.image(); }
    @Override public Bitmap readImage(Path file) throws IOException { return GameFeatures.readImage(file); }
    @Override public Bitmap readImage(byte[] data) throws IOException { return GameFeatures.readImage(data); }
    @Override public Picture picture(Bitmap bitmap) { checkThread(); return new GamePicture(bitmap); }
    @Override public Font font(Font.Weight weight, float size) { checkThread(); return GameFont.builtIn(weight, size); }
    @Override public Font font(byte[] trueType, float size) { return new GameFont(new Face(trueType), size); }
    @Override public double mouseX() { checkThread(); return GameFeatures.mouseX(); }
    @Override public double mouseY() { checkThread(); return GameFeatures.mouseY(); }
    @Override public void setCape(Bitmap cape) { checkThread(); GameFeatures.setCape(cape); }
    @Override public void clearCape() { checkThread(); GameFeatures.clearCape(); }
}
