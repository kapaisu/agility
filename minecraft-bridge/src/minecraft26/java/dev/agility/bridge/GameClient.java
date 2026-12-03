package dev.agility.bridge;

import dev.agility.api.ClientAccess;
import dev.agility.api.ArmorSlot;
import dev.agility.api.ItemView;
import dev.agility.api.PlayerSnapshot;
import dev.agility.api.ui.ClientScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import com.mojang.blaze3d.platform.InputConstants;
import dev.agility.loader.InputCodes;
import org.lwjgl.sdl.SDLMouse;

public final class GameClient implements ClientAccess {
    private final Minecraft minecraft = Minecraft.getInstance();

    public GameClient() { checkThread(); }

    private void checkThread() {
        if (!minecraft.isSameThread()) { throw new IllegalStateException("Minecraft client access requires the client thread"); }
    }

    @Override public int fps() { checkThread(); return minecraft.getFps(); }
    @Override public boolean inWorld() { checkThread(); return minecraft.level != null && minecraft.player != null; }
    @Override public boolean screenOpen() { checkThread(); return minecraft.gui.screen() != null; }
    @Override public boolean isCurrentScreen(ClientScreen screen) {
        checkThread();
        return minecraft.gui.screen() instanceof GameScreen bridge && bridge.delegate == screen;
    }

    @Override public boolean keyDown(int key) {
        checkThread();
        int nativeKey = InputCodes.toSdl(key);
        return nativeKey >= 0 && InputConstants.isKeyDown(nativeKey);
    }

    @Override public boolean mouseDown(int button) {
        checkThread();
        int nativeButton = InputCodes.mouseToSdl(button);
        return nativeButton >= 1 && (SDLMouse.SDL_GetMouseState(null, null) & (1 << (nativeButton - 1))) != 0;
    }

    @Override public void openScreen(ClientScreen screen) {
        checkThread();
        Screen previous = minecraft.gui.screen() instanceof GameScreen bridge ? bridge.previous : minecraft.gui.screen();
        minecraft.gui.setScreen(new GameScreen(screen, previous));
    }

    @Override public void closeScreen() {
        checkThread();
        if (minecraft.gui.screen() instanceof GameScreen bridge) { minecraft.gui.setScreen(bridge.previous); }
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
}
