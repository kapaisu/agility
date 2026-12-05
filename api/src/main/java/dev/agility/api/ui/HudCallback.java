package dev.agility.api.ui;

@FunctionalInterface
public interface HudCallback {
    void render(Canvas canvas) throws Exception;
}
