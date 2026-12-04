package dev.agility.loader;

final class GameEnvironment {
    private static volatile String version = AdapterRegistry.DEFAULT_VERSION;
    private GameEnvironment() {}
    static void select(GameAdapter adapter) { version = adapter.version(); }
    static String version() { return version; }
}
