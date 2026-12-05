package dev.agility.api;

@FunctionalInterface
public interface WorldCallback {
    void changed(boolean inWorld) throws Exception;
}
