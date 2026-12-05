package dev.agility.api;

@FunctionalInterface
public interface KeyCallback {
    boolean onKey(int key, int scancode, int action, int modifiers) throws Exception;
}
