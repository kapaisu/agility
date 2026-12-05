package dev.agility.bridge;

import com.mojang.blaze3d.platform.NativeImage;
import dev.agility.api.ui.Bitmap;
import dev.agility.api.ui.Picture;
import net.minecraft.client.renderer.texture.DynamicTexture;

final class GamePicture implements Picture {
    private static int next;
    final Object id;
    private DynamicTexture texture;
    private int width;
    private int height;
    private boolean closed;

    GamePicture(Bitmap bitmap) {
        id = AssetCompat.id("picture/" + next++);
        width = bitmap.width();
        height = bitmap.height();
        texture = AssetCompat.texture(id, image(bitmap));
    }

    private static NativeImage image(Bitmap bitmap) {
        NativeImage image = new NativeImage(bitmap.width(), bitmap.height(), true);
        write(image, bitmap);
        return image;
    }

    private static void write(NativeImage image, Bitmap bitmap) {
        for (int y = 0; y < bitmap.height(); y++) {
            for (int x = 0; x < bitmap.width(); x++) { AssetCompat.setPixel(image, x, y, bitmap.pixel(x, y)); }
        }
    }

    boolean open() { return !closed; }
    @Override public int width() { return width; }
    @Override public int height() { return height; }

    @Override public void update(Bitmap bitmap) {
        if (closed) { throw new IllegalStateException("Picture is closed"); }
        if (bitmap.width() == width && bitmap.height() == height) {
            write(texture.getPixels(), bitmap);
            texture.upload();
            return;
        }
        width = bitmap.width();
        height = bitmap.height();
        texture = AssetCompat.texture(id, image(bitmap));
    }

    @Override public void close() {
        if (closed) { return; }
        closed = true;
        AssetCompat.release(id);
    }
}
