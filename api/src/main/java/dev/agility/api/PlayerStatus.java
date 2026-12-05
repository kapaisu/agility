package dev.agility.api;

public record PlayerStatus(boolean available, String name, String uuid, float health, float maxHealth, int food,
                           int experienceLevel, float yaw, float pitch, boolean onGround, String gameMode) {
    public static final PlayerStatus EMPTY = new PlayerStatus(false, "", "", 0, 0, 0, 0, 0, 0, false, "");
}
