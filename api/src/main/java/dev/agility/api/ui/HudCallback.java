package dev.agility.api.ui;

@FunctionalInterface
public interface HudCallback {
    /** Runs during GUI extraction after the vanilla HUD, with no screen open and the HUD visible. */
    void render(Canvas canvas) throws Exception;
}
