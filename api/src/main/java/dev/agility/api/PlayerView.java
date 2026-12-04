package dev.agility.api;

import java.util.Objects;
import java.util.UUID;

public record PlayerView(UUID id, String name, String dimension, double x, double y, double z, int latencyMillis) {
    public PlayerView {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(dimension, "dimension");
    }
}
