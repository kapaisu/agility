package dev.agility.loader;

import dev.agility.api.Environment;
import java.io.IOException;
import java.util.List;
import java.util.Properties;

final class AdapterRegistry {
    static final String DEFAULT_VERSION = "1.21.11";
    private AdapterRegistry() {}

    static MinecraftAdapter select(String version, String namespace) throws IOException {
        return (MinecraftAdapter) select(version, Environment.CLIENT, namespace);
    }

    static GameAdapter select(String version, Environment environment, String namespace) throws IOException {
        boolean server = environment == Environment.SERVER;
        List<String> installed = server ? serverVersions() : versions();
        if (!installed.contains(version)) {
            throw new IOException("Unsupported Minecraft " + version + (server ? " server" : "") + "; installed adapters: " + installed);
        }
        Properties properties = properties("/dev/agility/adapters/" + version + (server ? "-server" : "") + ".properties");
        if (!namespace.equals(properties.getProperty("runtimeNamespace"))) {
            throw new IOException("Adapter " + version + " ships a " + properties.getProperty("runtimeNamespace")
                    + " bridge; unsupported runtime namespace: " + namespace);
        }
        return server ? new ServerAdapter(version, namespace, properties) : new MinecraftAdapter(version, namespace, properties);
    }

    static List<String> versions() throws IOException {
        return List.of(properties("/dev/agility/adapters/index.properties").getProperty("versions").split(","));
    }

    static List<String> serverVersions() throws IOException {
        return List.of(properties("/dev/agility/adapters/index.properties").getProperty("serverVersions", "").split(","));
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
