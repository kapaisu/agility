package dev.agility.api;

/** Client-thread world presence transition, observed after a client tick. */
@FunctionalInterface
public interface WorldCallback {
    void changed(boolean inWorld) throws Exception;
}
