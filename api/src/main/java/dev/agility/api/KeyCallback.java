package dev.agility.api;

@FunctionalInterface
public interface KeyCallback {
    /** Return true to consume the event before Minecraft handles it. Actions: release=0, press=1, repeat=2. */
    boolean onKey(int key, int scancode, int action, int modifiers) throws Exception;
}
