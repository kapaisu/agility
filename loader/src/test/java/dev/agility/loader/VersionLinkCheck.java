package dev.agility.loader;

public final class VersionLinkCheck {
    private VersionLinkCheck() {}
    public static void main(String[] arguments) throws Exception {
        MinecraftAdapter adapter = AdapterRegistry.select(System.getProperty("agility.minecraft"), "official");
        for (String name : adapter.targets()) {
            Class<?> type = Class.forName(name.replace('/', '.'), false, ClassLoader.getSystemClassLoader());
            System.out.println("Verified " + type.getName() + " methods=" + type.getDeclaredMethods().length);
        }
        for (String name : new String[]{"GameClient", "GameCanvas", "GameHooks", "GameScreen"}) {
            Class<?> type = Class.forName("dev.agility.bridge." + name, false, ClassLoader.getSystemClassLoader());
            System.out.println("Linked " + type.getName() + " methods=" + type.getDeclaredMethods().length);
        }
        RealClientLinkCheck.checkBridgeReferences();
    }
}
