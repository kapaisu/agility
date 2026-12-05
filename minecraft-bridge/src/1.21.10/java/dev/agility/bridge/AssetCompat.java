package dev.agility.bridge;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.level.Level;

final class AssetCompat {
    private AssetCompat() {}

    static Object id(String path) { return ResourceLocation.fromNamespaceAndPath("agility", path); }

    static DynamicTexture texture(Object id, NativeImage image) {
        DynamicTexture texture = new DynamicTexture(() -> "agility " + id, image);
        Minecraft.getInstance().getTextureManager().register((ResourceLocation) id, texture);
        return texture;
    }

    static void release(Object id) { Minecraft.getInstance().getTextureManager().release((ResourceLocation) id); }

    static void setPixel(NativeImage image, int x, int y, int argb) { image.setPixel(x, y, argb); }

    static void blit(GuiGraphics graphics, Object id, int x, int y, int width, int height,
                     int sourceX, int sourceY, int sourceWidth, int sourceHeight, int textureWidth, int textureHeight) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, (ResourceLocation) id, x, y, sourceX, sourceY, width, height, sourceWidth, sourceHeight, textureWidth, textureHeight);
    }

    static Object withCape(Object skin, Object id) {
        PlayerSkin current = (PlayerSkin) skin;
        return new PlayerSkin(current.body(), new ClientAsset.ResourceTexture((ResourceLocation) id, (ResourceLocation) id), current.elytra(), current.model(), current.secure());
    }

    static String key(ResourceKey<?> key) { return key.location().toString(); }

    static SoundEvent sound(String id) {
        ResourceLocation parsed = ResourceLocation.tryParse(id);
        return parsed == null ? null : BuiltInRegistries.SOUND_EVENT.getValue(parsed);
    }

    static void chat(Component message) { Minecraft.getInstance().gui.getChat().addMessage(message); }

    static long dayTime(Level level) { return level.getDayTime(); }
}
