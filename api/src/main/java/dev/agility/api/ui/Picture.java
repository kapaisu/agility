package dev.agility.api.ui;

public interface Picture extends AutoCloseable {
    int width();
    int height();
    void update(Bitmap bitmap);
    @Override void close();
}
