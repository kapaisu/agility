package dev.agility.api.ui;

/** A bitmap uploaded to the GPU so screens and the HUD can draw it. Close it when it is no longer needed. */
public interface Picture extends AutoCloseable {
    int width();
    int height();
    void update(Bitmap bitmap);
    @Override void close();
}
