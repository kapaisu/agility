package dev.agility.api;

public record PlayerSnapshot(boolean available, double x, double y, double z,
                             double horizontalSpeed, int latencyMillis, boolean sprinting) {
    public static final PlayerSnapshot EMPTY = new PlayerSnapshot(false, 0, 0, 0, 0, -1, false);
}
