package dev.agility.bridge;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;

final class AssetCompat {
    private AssetCompat() {}

    static Object id(String path) { return ResourceLocation.fromNamespaceAndPath("agility", path); }

    static DynamicTexture texture(Object id, NativeImage image) {
        DynamicTexture texture = new DynamicTexture(image);
        Minecraft.getInstance().getTextureManager().register((ResourceLocation) id, texture);
        return texture;
    }

    static void release(Object id) { Minecraft.getInstance().getTextureManager().release((ResourceLocation) id); }

    static void setPixel(NativeImage image, int x, int y, int argb) { image.setPixelRGBA(x, y, argb & 0xff00ff00 | (argb >> 16) & 0xff | (argb & 0xff) << 16); }


    static void push(GuiGraphics graphics, float x, float y, float scale) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(scale, scale, 1);
    }

    static void pop(GuiGraphics graphics) { graphics.pose().popPose(); }

    private static BufferBuilder quads;
    private static Object quadTexture;
    private static int quadColor;

    static void quad(GuiGraphics graphics, Object id, int x, int y, int width, int height,
                     int u, int v, int uWidth, int vHeight, int textureWidth, int textureHeight, int argb) {
        if (quads != null && (quadTexture != id || quadColor != argb)) { flushQuads(graphics); }
        if (quads == null) {
            graphics.flush();
            quads = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            quadTexture = id;
            quadColor = argb;
        }
        Matrix4f pose = graphics.pose().last().pose();
        float u0 = (float) u / textureWidth, u1 = (float) (u + uWidth) / textureWidth;
        float v0 = (float) v / textureHeight, v1 = (float) (v + vHeight) / textureHeight;
        quads.addVertex(pose, x, y, 0).setUv(u0, v0);
        quads.addVertex(pose, x, y + height, 0).setUv(u0, v1);
        quads.addVertex(pose, x + width, y + height, 0).setUv(u1, v1);
        quads.addVertex(pose, x + width, y, 0).setUv(u1, v0);
    }

    static void flushQuads(GuiGraphics graphics) {
        if (quads == null) { return; }
        MeshData mesh = quads.build();
        Object texture = quadTexture;
        int color = quadColor;
        quads = null;
        quadTexture = null;
        if (mesh == null) { return; }
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, (ResourceLocation) texture);
        RenderSystem.setShaderColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, (color >>> 24) / 255f);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        BufferUploader.drawWithShader(mesh);
        RenderSystem.disableBlend();
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    static Object withCape(Object skin, Object id) {
        PlayerSkin current = (PlayerSkin) skin;
        return new PlayerSkin(current.texture(), current.textureUrl(), (ResourceLocation) id, current.elytraTexture(), current.model(), current.secure());
    }

    static String key(ResourceKey<?> key) { return key.location().toString(); }

    static SoundEvent sound(String id) {
        ResourceLocation parsed = ResourceLocation.tryParse(id);
        return parsed == null ? null : BuiltInRegistries.SOUND_EVENT.get(parsed);
    }

    static void chat(Component message) { Minecraft.getInstance().gui.getChat().addMessage(message); }

    static long dayTime(Level level) { return level.getDayTime(); }
}
