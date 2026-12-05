package dev.agility.bridge;

import dev.agility.api.ui.Canvas;
import dev.agility.api.ui.Picture;
import dev.agility.api.ItemView;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public final class GameCanvas implements Canvas {
    private static final int[][] CORNERS = corners();
    private GuiGraphicsExtractor graphics;
    private final Map<ItemView, ItemStack> items = new LinkedHashMap<>();

    void begin(GuiGraphicsExtractor value) { graphics = value; }
    void end() { graphics = null; }
    @Override public int width() { return graphics.guiWidth(); }
    @Override public int height() { return graphics.guiHeight(); }

    @Override public void fill(int x, int y, int width, int height, int argb) {
        if (width > 0 && height > 0) { graphics.fill(x, y, x + width, y + height, argb); }
    }

    @Override public void roundedRect(int x, int y, int width, int height, int radius, int argb) {
        int r = Math.max(0, Math.min(16, Math.min(radius, Math.min(width, height) / 2)));
        if (r == 0) { fill(x, y, width, height, argb); return; }
        fill(x, y + r, width, height - r * 2, argb);
        int[] corners = CORNERS[r];
        for (int row = 0; row < r;) {
            int inset = corners[row];
            int next = row + 1;
            while (next < r && corners[next] == inset) { next++; }
            fill(x + inset, y + row, width - inset * 2, next - row, argb);
            fill(x + inset, y + height - next, width - inset * 2, next - row, argb);
            row = next;
        }
    }

    @Override public void text(String text, int x, int y, int argb) {
        graphics.text(Minecraft.getInstance().font, text, x, y, argb, false);
    }

    @Override public int textWidth(String text) { return Minecraft.getInstance().font.width(text); }

    @Override public void picture(Picture picture, int x, int y, int width, int height, int sourceX, int sourceY, int sourceWidth, int sourceHeight) {
        if (picture instanceof GamePicture texture && texture.open() && width > 0 && height > 0) {
            AssetCompat.blit(graphics, texture.id, x, y, width, height, sourceX, sourceY, sourceWidth, sourceHeight, texture.width(), texture.height());
        }
    }

    @Override public void item(ItemView item, int x, int y) {
        if (item.empty()) { return; }
        ItemStack stack = items.get(item);
        if (stack == null) {
            var type = BuiltInRegistries.ITEM.getValue(Identifier.parse(item.id()));
            stack = new ItemStack(type, item.count());
            stack.setDamageValue(item.damage());
            if (items.size() >= 16) { items.remove(items.keySet().iterator().next()); }
            items.put(item, stack);
        }
        graphics.item(stack, x, y);
    }

    private static int[][] corners() {
        int[][] result = new int[17][];
        for (int radius = 0; radius <= 16; radius++) {
            result[radius] = new int[radius];
            for (int y = 0; y < radius; y++) {
                double dy = radius - y - 0.5;
                result[radius][y] = (int) Math.ceil(radius - Math.sqrt(radius * radius - dy * dy) - 0.5);
            }
        }
        return result;
    }
}
