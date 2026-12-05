package dev.agility.bridge;

import dev.agility.api.PlayerStatus;
import dev.agility.api.WorldInfo;
import dev.agility.api.ui.Bitmap;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

final class GameFeatures {
    private static final long MAX_IMAGE_BYTES = 64L * 1024 * 1024;
    static GamePicture cape;
    private GameFeatures() {}

    static PlayerStatus status() {
        Minecraft minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null) { return PlayerStatus.EMPTY; }
        String mode = minecraft.gameMode == null ? "" : minecraft.gameMode.getPlayerMode().getName();
        return new PlayerStatus(true, player.getName().getString(), player.getUUID().toString(), player.getHealth(), player.getMaxHealth(),
                player.getFoodData().getFoodLevel(), player.experienceLevel, player.getYRot(), player.getXRot(), player.onGround(), mode);
    }

    static WorldInfo world() {
        Minecraft minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        var player = minecraft.player;
        if (level == null || player == null) { return WorldInfo.EMPTY; }
        String biome = level.getBiome(player.blockPosition()).unwrapKey().map(AssetCompat::key).orElse("");
        long time = AssetCompat.dayTime(level);
        var server = minecraft.getCurrentServer();
        return new WorldInfo(true, AssetCompat.key(level.dimension()), biome, time % 24000, time / 24000,
                level.isRaining(), level.isThundering(), minecraft.hasSingleplayerServer(), server == null ? "" : server.ip);
    }

    static Path gameDirectory() { return Minecraft.getInstance().gameDirectory.toPath(); }

    static void chat(String message) { AssetCompat.chat(Component.literal(message)); }

    static void sendChat(String message) {
        var player = Minecraft.getInstance().player;
        if (player == null) { throw new IllegalStateException("Join a world before sending chat"); }
        player.connection.sendChat(message);
    }

    static void sendCommand(String command) {
        var player = Minecraft.getInstance().player;
        if (player == null) { throw new IllegalStateException("Join a world before sending commands"); }
        player.connection.sendCommand(command.startsWith("/") ? command.substring(1) : command);
    }

    static String clipboard() { return Minecraft.getInstance().keyboardHandler.getClipboard(); }

    static void setClipboard(String text) { Minecraft.getInstance().keyboardHandler.setClipboard(text); }

    static void playSound(String id, float volume, float pitch) {
        var sound = AssetCompat.sound(id);
        if (sound == null) { throw new IllegalArgumentException("Unknown sound " + id); }
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    static Bitmap readImage(Path file) throws IOException {
        if (Files.size(file) > MAX_IMAGE_BYTES) { throw new IOException("Pictures can be up to 64 MB"); }
        return readImage(Files.readAllBytes(file));
    }

    static Bitmap readImage(byte[] bytes) throws IOException {
        if (bytes.length > MAX_IMAGE_BYTES) { throw new IOException("Pictures can be up to 64 MB"); }
        ByteBuffer input = MemoryUtil.memAlloc(bytes.length);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            input.put(bytes).flip();
            IntBuffer width = stack.mallocInt(1), height = stack.mallocInt(1), channels = stack.mallocInt(1);
            if (!STBImage.stbi_info_from_memory(input, width, height, channels)) { throw new IOException("Not a picture: " + STBImage.stbi_failure_reason()); }
            if (width.get(0) > 8192 || height.get(0) > 8192) { throw new IOException("Pictures can be up to 8192 pixels on each side"); }
            ByteBuffer pixels = STBImage.stbi_load_from_memory(input, width, height, channels, 4);
            if (pixels == null) { throw new IOException("Could not read the picture: " + STBImage.stbi_failure_reason()); }
            try {
                int w = width.get(0), h = height.get(0);
                int[] argb = new int[w * h];
                for (int i = 0; i < argb.length; i++) {
                    int r = pixels.get(i * 4) & 255, g = pixels.get(i * 4 + 1) & 255, b = pixels.get(i * 4 + 2) & 255, a = pixels.get(i * 4 + 3) & 255;
                    argb[i] = a << 24 | r << 16 | g << 8 | b;
                }
                return new Bitmap(w, h, argb);
            } finally { STBImage.stbi_image_free(pixels); }
        } finally { MemoryUtil.memFree(input); }
    }

    static double mouseX() {
        var window = Minecraft.getInstance().getWindow();
        return Minecraft.getInstance().mouseHandler.xpos() * window.getGuiScaledWidth() / Math.max(1, window.getScreenWidth());
    }

    static double mouseY() {
        var window = Minecraft.getInstance().getWindow();
        return Minecraft.getInstance().mouseHandler.ypos() * window.getGuiScaledHeight() / Math.max(1, window.getScreenHeight());
    }

    static void setCape(Bitmap bitmap) {
        if (cape == null) { cape = new GamePicture(bitmap); }
        else { cape.update(bitmap); }
    }

    static void clearCape() {
        if (cape == null) { return; }
        cape.close();
        cape = null;
    }
}
