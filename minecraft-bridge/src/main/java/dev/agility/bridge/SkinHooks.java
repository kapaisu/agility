package dev.agility.bridge;

import net.minecraft.client.Minecraft;

public final class SkinHooks {
    private static final ThreadLocal<Object> PLAYER = new ThreadLocal<>();
    private SkinHooks() {}

    public static void enter(Object player) { PLAYER.set(player); }

    public static Object skin(Object skin) {
        Object player = PLAYER.get();
        PLAYER.set(null);
        GamePicture cape = GameFeatures.cape;
        if (cape == null || skin == null || player == null || player != Minecraft.getInstance().player) { return skin; }
        return AssetCompat.withCape(skin, cape.id);
    }
}
