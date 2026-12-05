package dev.agility.bridge;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.DynamicTexture;

final class AtlasTexture {
    private static Object id;
    private static DynamicTexture texture;
    private static NativeImage image;

    private AtlasTexture() {}

    static Object id() {
        if (id == null) {
            image = new NativeImage(Atlas.SIZE, Atlas.SIZE, true);
            id = AssetCompat.id("atlas");
            texture = AssetCompat.texture(id, image);
        }
        return id;
    }

    static void sync(Atlas atlas) {
        if (!atlas.dirty()) { return; }
        id();
        byte[] alpha = atlas.alpha;
        for (int y = atlas.dirtyY0; y < atlas.dirtyY1; y++) {
            int row = y * Atlas.SIZE;
            for (int x = atlas.dirtyX0; x < atlas.dirtyX1; x++) {
                AssetCompat.setPixel(image, x, y, (alpha[row + x] & 255) << 24 | 0xffffff);
            }
        }
        atlas.clean();
        texture.upload();
    }
}
