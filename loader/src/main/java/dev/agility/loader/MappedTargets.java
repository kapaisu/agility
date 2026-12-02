package dev.agility.loader;

import dev.agility.api.transform.FieldTarget;
import dev.agility.api.transform.MethodTarget;
import java.io.IOException;
import java.util.Properties;
import java.util.jar.JarFile;

/** Per-mod named aliases, remapped at build time. No full Mojang mapping file is shipped. */
final class MappedTargets {
    private final Properties properties = new Properties();
    MappedTargets(ModDescriptor mod) throws IOException {
        try (JarFile jar = new JarFile(mod.jar().toFile())) {
            var entry = jar.getJarEntry("agility.targets.properties");
            if (entry != null) {
                try (var input = jar.getInputStream(entry)) { properties.load(input); }
            }
        }
    }
    boolean contains(String alias) { return properties.containsKey(alias + ".owner"); }
    private String get(String alias, String key) {
        String result = properties.getProperty(alias + "." + key);
        if (result == null || result.isBlank()) { throw new IllegalArgumentException("Missing target " + alias + "." + key); }
        return result;
    }
    MethodTarget method(String alias) {
        if (!properties.getProperty(alias + ".kind", "method").equals("method")) { throw new IllegalArgumentException("Not a method: " + alias); }
        return new MethodTarget(get(alias, "owner"), get(alias, "name"), get(alias, "descriptor"));
    }
    FieldTarget field(String alias) {
        if (!properties.getProperty(alias + ".kind", "method").equals("field")) { throw new IllegalArgumentException("Not a field: " + alias); }
        return new FieldTarget(get(alias, "owner"), get(alias, "name"), get(alias, "descriptor"));
    }
}
