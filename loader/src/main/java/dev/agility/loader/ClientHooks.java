package dev.agility.loader;

import dev.agility.api.ui.Canvas;

/** Internal bytecode bridge. Mods should use ModContext instead. */
public final class ClientHooks {
    private static volatile LoaderRuntime runtime;

    private ClientHooks() {}

    static void install(LoaderRuntime value) {
        if (runtime != null) { throw new IllegalStateException("Agility is already installed"); }
        runtime = value;
    }

    public static void afterTick() {
        LoaderRuntime current = runtime;
        if (current != null) { current.tick(); }
    }

    public static void afterFrame() {
        LoaderRuntime current = runtime;
        if (current != null) { current.frame(); }
    }

    public static void hud(Canvas canvas) {
        LoaderRuntime current = runtime;
        if (current != null) { current.hud(canvas); }
    }

    public static boolean key(int key, int scancode, int action, int modifiers) {
        LoaderRuntime current = runtime;
        return current != null && current.key(key, scancode, action, modifiers);
    }

    public static boolean packet(Object connection, Object packet, boolean outbound) {
        LoaderRuntime current = runtime;
        return current != null && current.packet(connection, packet, outbound);
    }
    public static void worldRender(Object renderer, Object camera) {
        LoaderRuntime current = runtime;
        if (current != null) { current.worldRender(renderer, camera); }
    }
    public static void entityRender(Object state, Object camera, double x, double y, double z, Object pose, Object collector) {
        LoaderRuntime current = runtime;
        if (current != null) { current.entityRender(state, camera, x, y, z, pose, collector); }
    }
}
