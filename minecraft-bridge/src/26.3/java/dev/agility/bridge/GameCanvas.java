package dev.agility.bridge;

import dev.agility.api.ItemView;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public final class GameCanvas extends Painter {
    private GuiGraphicsExtractor graphics;
    private final Map<ItemView, ItemStack> items = new LinkedHashMap<>();

    void begin(GuiGraphicsExtractor value) {
        graphics = value;
        beginFrame();
    }

    void end() {
        if (graphics == null) { return; }
        try { endFrame(); }
        finally { graphics = null; }
    }

    @Override public int width() { return graphics.guiWidth(); }
    @Override public int height() { return graphics.guiHeight(); }
    @Override float guiScale() { return Minecraft.getInstance().getWindow().getGuiScale(); }
    @Override void openQuads() { AssetCompat.push(graphics, 0, 0, 1 / scale()); }
    @Override Object atlasTexture() { return AtlasTexture.id(); }

    @Override void quad(Object texture, int x, int y, int width, int height, int u, int v, int uWidth, int vHeight, int textureWidth, int textureHeight, int argb) {
        AssetCompat.quad(graphics, texture, x, y, width, height, u, v, uWidth, vHeight, textureWidth, textureHeight, argb);
    }

    @Override void closeQuads() {
        AtlasTexture.sync(ATLAS);
        AssetCompat.pop(graphics);
    }

    @Override void scissor(int x0, int y0, int x1, int y1) { graphics.enableScissor(x0, y0, x1, y1); }
    @Override void unscissor() { graphics.disableScissor(); }

    @Override void vanillaText(String text, float x, float y, int argb) {
        AssetCompat.push(graphics, x, y, 1);
        graphics.text(Minecraft.getInstance().font, text, 0, 0, argb, false);
        AssetCompat.pop(graphics);
    }

    @Override public int textWidth(String text) { return Minecraft.getInstance().font.width(text); }

    @Override public void item(ItemView item, int x, int y) {
        if (item.empty() || Minecraft.getInstance().level == null) { return; }
        ItemStack stack = items.get(item);
        if (stack == null) {
            var type = BuiltInRegistries.ITEM.getValue(Identifier.parse(item.id()));
            stack = new ItemStack(type, item.count());
            stack.setDamageValue(item.damage());
            if (items.size() >= 16) { items.remove(items.keySet().iterator().next()); }
            items.put(item, stack);
        }
        AssetCompat.push(graphics, offsetX, offsetY, 1);
        graphics.item(stack, x, y);
        AssetCompat.pop(graphics);
    }
}
