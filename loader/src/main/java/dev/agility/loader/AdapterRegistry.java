package dev.agility.loader;

import java.io.IOException;
import java.util.List;
import java.util.Properties;

/** Only bundled, verified adapters are selectable. Mods cannot silently replace loader hooks. */
final class AdapterRegistry {
    static final String DEFAULT_VERSION = defaultVersion();
    private static String defaultVersion() {
        try { return versions().getFirst(); }
        catch (IOException exception) { throw new ExceptionInInitializerError(exception); }
    }
    private AdapterRegistry() {}

    static MinecraftAdapter select(String version, String namespace) throws IOException {
        if (!versions().contains(version)) {
            throw new IOException("Unsupported Minecraft " + version + "; installed adapters: " + versions());
        }
        Properties properties = properties("/dev/agility/adapters/" + version + ".properties");
        if (!namespace.equals(properties.getProperty("runtimeNamespace"))) {
            throw new IOException("Adapter " + version + " ships a " + properties.getProperty("runtimeNamespace")
                    + " bridge; unsupported runtime namespace: " + namespace);
        }
        return new MinecraftAdapter(version, namespace, properties);
    }

    static List<String> versions() throws IOException {
        return List.of(properties("/dev/agility/adapters/index.properties").getProperty("versions").split(","));
    }

    static Properties properties(String resource) throws IOException {
        Properties properties = new Properties();
        try (var input = AdapterRegistry.class.getResourceAsStream(resource)) {
            if (input == null) { throw new IOException("Missing adapter resource " + resource); }
            properties.load(input);
        }
        return properties;
    }
}
