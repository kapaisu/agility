package dev.agility.loader;

/** Runs in a separate JVM with the packaged agent and the packaged example mod. */
public final class AgentSmoke {
    private AgentSmoke() {}

    public static void main(String[] arguments) throws Exception {
        try {
            Class.forName("dev.agility.example.ExampleMod");
            throw new IllegalStateException("Mod classes leaked onto the system classpath");
        } catch (ClassNotFoundException expected) {
            System.out.println("[Agility Smoke] Mod classes are isolated from the system classpath");
        }
        Class<?> client = Class.forName("gfj");
        Object instance = client.getDeclaredConstructor().newInstance();
        for (int i = 0; i < 100; i++) {
            client.getMethod("x").invoke(instance);
            client.getMethod("d", boolean.class).invoke(instance, true);
        }
        System.out.println("[Agility Smoke] Completed 100 client ticks and frames");
    }
}
