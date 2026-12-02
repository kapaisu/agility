package dev.agility.loader;

/** Runtime metadata comes from the selected, validated adapter. */
final class GameEnvironment {
    private static volatile String version = AdapterRegistry.DEFAULT_VERSION;
    private GameEnvironment() {}
    static void select(MinecraftAdapter adapter) { version = adapter.version(); }
    static String version() { return version; }
}
