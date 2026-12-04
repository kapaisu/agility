package dev.agility.loader;

public final class ServerHooks {
    private static volatile LoaderRuntime runtime;
    private static Object joining;

    private ServerHooks() {}

    static void install(LoaderRuntime value) {
        if (runtime != null) { throw new IllegalStateException("Agility is already installed"); }
        runtime = value;
    }

    public static void beforeTick(Object server) {
        LoaderRuntime current = runtime;
        if (current != null) { current.beforeServerTick(server); }
    }

    public static void afterTick() {
        LoaderRuntime current = runtime;
        if (current != null) { current.tick(); }
    }

    public static void stopping() {
        LoaderRuntime current = runtime;
        if (current != null) { current.serverStopping(); }
    }

    public static void joining(Object player) { joining = player; }

    public static void joined() {
        Object player = joining;
        joining = null;
        LoaderRuntime current = runtime;
        if (current != null && player != null) { current.playerJoined(player); }
    }

    public static void leaving(Object player) {
        LoaderRuntime current = runtime;
        if (current != null) { current.playerLeaving(player); }
    }

    public static void commandsCreated(Object commands) {
        LoaderRuntime current = runtime;
        if (current != null) { current.commandsCreated(commands); }
    }

    public static boolean packet(Object connection, Object packet, boolean outbound) {
        LoaderRuntime current = runtime;
        return current != null && current.packet(connection, packet, outbound);
    }
}
