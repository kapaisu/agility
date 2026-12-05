package dev.agility.api;

public record WorldInfo(boolean available, String dimension, String biome, long dayTime, long day,
                        boolean raining, boolean thundering, boolean singleplayer, String server) {
    public static final WorldInfo EMPTY = new WorldInfo(false, "", "", 0, 0, false, false, false, "");
}
