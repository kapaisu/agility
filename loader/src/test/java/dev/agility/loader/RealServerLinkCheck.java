package dev.agility.loader;

public final class RealServerLinkCheck {
    private RealServerLinkCheck() {}

    public static void main(String[] arguments) throws Exception {
        String version = AgilityAgent.minecraftVersion();
        GameAdapter adapter = AdapterRegistry.select(version, dev.agility.api.Environment.SERVER, "official");
        RealClientLinkCheck.linkTargets(adapter, "dev.agility.bridge.server.GameServer", "dev.agility.bridge.server.CommandSource");
        RealClientLinkCheck.checkBridgeReferences(version, "dev/agility/bridge/server/", null);
        System.out.println("JVM verified all Minecraft " + version + " server hooks and Agility's server bridge without starting the server");
    }
}
