package dev.agility.loader;

import dev.agility.api.Environment;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.jar.JarFile;

record ModDescriptor(String id, String version, String entrypoint, List<String> depends, Path jar,
                     List<Dependency> required, List<Dependency> optional, List<Dependency> conflicts,
                     String bootstrap, String environment, String mappings) {
    static final String RESOURCE = "agility.mod.properties";
    static final List<String> ENVIRONMENTS = List.of("client", "server", "*");

    ModDescriptor(String id, String version, String entrypoint, List<String> depends, Path jar) {
        this(id, version, entrypoint, List.copyOf(depends), jar,
                depends.stream().map(name -> new Dependency(name, "*", VersionRange.parse("*"))).toList(),
                List.of(), List.of(), "", "client", "");
    }

    boolean runsOn(Environment side) {
        return environment.equals("*") || environment.equals(side.name().toLowerCase(java.util.Locale.ROOT));
    }

    static ModDescriptor read(Path jar) throws IOException {
        return read(jar, AdapterRegistry.DEFAULT_VERSION);
    }

    static ModDescriptor read(Path jar, String minecraft) throws IOException {
        Properties properties = new Properties();
        try (JarFile file = new JarFile(jar.toFile())) {
            var entry = file.getJarEntry(RESOURCE);
            if (entry == null) {
                throw new IOException(jar.getFileName() + " has no " + RESOURCE
                        + "; only native Agility mods belong in agility/mods");
            }
            try (var input = file.getInputStream(entry)) { properties.load(input); }
        }
        String id = required(properties, "id", jar);
        checkId(id);
        if (!properties.getProperty("namespace", "official").equals("official")) {
            throw new IOException(id + ": unmapped development JAR; install the remapped runtime JAR");
        }
        String version = required(properties, "version", jar);
        try { Version.parse(version); }
        catch (IllegalArgumentException exception) { throw new IOException(id + ": " + exception.getMessage(), exception); }
        String entrypoint = required(properties, "entrypoint", jar);
        checkEntrypoint(entrypoint, id);
        if (!required(properties, "api", jar).equals("1")) {
            throw new IOException(id + " needs an unsupported Agility API version");
        }
        String gameRange = required(properties, "minecraft", jar);
        try {
            if (!VersionRange.parse(gameRange).matches(minecraft)) {
                throw new IOException(id + " requires Minecraft " + gameRange + ", installed " + minecraft);
            }
        } catch (IllegalArgumentException exception) { throw new IOException(id + ": invalid Minecraft constraint", exception); }
        String environment = required(properties, "environment", jar);
        if (!ENVIRONMENTS.contains(environment)) {
            throw new IOException(id + ": environment must be client, server or *");
        }
        String mappings = properties.getProperty("mappings", "").trim();
        if (!mappings.isEmpty() && !mappings.equals("client") && !mappings.equals("server")) {
            throw new IOException(id + ": mappings must be client or server");
        }
        if (!mappings.isEmpty() && !environment.equals("*") && !environment.equals(mappings)) {
            throw new IOException(id + ": a " + environment + " mod was remapped with " + mappings + " mappings");
        }
        List<Dependency> required = Dependency.parse(properties.getProperty("depends", ""));
        List<Dependency> optional = Dependency.parse(properties.getProperty("optional", ""));
        List<Dependency> conflicts = Dependency.parse(properties.getProperty("conflicts", ""));
        for (Dependency dependency : optional) {
            if (required.stream().anyMatch(item -> item.id().equals(dependency.id()))) {
                throw new IOException(id + ": dependency is both required and optional: " + dependency.id());
            }
        }
        String bootstrap = properties.getProperty("bootstrap", "").trim();
        if (!bootstrap.isEmpty()) { checkEntrypoint(bootstrap, id); }
        return new ModDescriptor(id, version, entrypoint, required.stream().map(Dependency::id).toList(),
                jar.toAbsolutePath(), required, optional, conflicts, bootstrap, environment, mappings);
    }

    private static String required(Properties properties, String key, Path jar) throws IOException {
        String value = properties.getProperty(key, "").trim();
        if (value.isEmpty()) { throw new IOException(jar.getFileName() + ": missing " + key); }
        return value;
    }

    private static void checkEntrypoint(String entrypoint, String id) throws IOException {
        if (!entrypoint.matches("[A-Za-z_$][\\w$]*(\\.[A-Za-z_$][\\w$]*)*")) {
            throw new IOException("Invalid entrypoint for " + id + ": " + entrypoint);
        }
    }

    static void checkId(String id) throws IOException {
        if (!id.matches("[a-z][a-z0-9_-]{1,63}")) {
            throw new IOException("Invalid mod id: " + id);
        }
    }
}
