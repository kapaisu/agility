package dev.agility.api;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;

public final class Config {
    private final Path file;
    private final Map<String, String> values = new TreeMap<>();
    private boolean dirty;

    private Config(Path file) { this.file = file; }

    public static Config open(Path file) {
        Config config = new Config(file.toAbsolutePath());
        if (Files.isRegularFile(file)) {
            Properties properties = new Properties();
            try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) { properties.load(reader); }
            catch (IOException exception) { throw new UncheckedIOException("Could not read " + file, exception); }
            for (String key : properties.stringPropertyNames()) { config.values.put(key, properties.getProperty(key)); }
        }
        return config;
    }

    public Path file() { return file; }
    public synchronized Set<String> keys() { return Set.copyOf(values.keySet()); }
    public synchronized boolean has(String key) { return values.containsKey(key); }

    public synchronized String string(String key, String fallback) { return values.getOrDefault(key, fallback); }

    public synchronized boolean flag(String key, boolean fallback) {
        String value = values.get(key);
        return "true".equals(value) || (!"false".equals(value) && fallback);
    }

    public synchronized int integer(String key, int fallback) {
        try { return Integer.parseInt(values.get(key)); }
        catch (NumberFormatException exception) { return fallback; }
    }

    public synchronized int integer(String key, int fallback, int min, int max) {
        return Math.max(min, Math.min(max, integer(key, fallback)));
    }

    public synchronized double number(String key, double fallback) {
        String value = values.get(key);
        if (value == null) { return fallback; }
        try {
            double parsed = Double.parseDouble(value);
            return Double.isFinite(parsed) ? parsed : fallback;
        } catch (NumberFormatException exception) { return fallback; }
    }

    public synchronized Config set(String key, String value) {
        if (key == null || key.isEmpty()) { throw new IllegalArgumentException("Config keys must not be empty"); }
        if (value == null) { return remove(key); }
        if (!value.equals(values.put(key, value))) { dirty = true; }
        return this;
    }

    public Config set(String key, boolean value) { return set(key, Boolean.toString(value)); }
    public Config set(String key, int value) { return set(key, Integer.toString(value)); }
    public Config set(String key, double value) { return set(key, Double.toString(value)); }

    public synchronized Config remove(String key) {
        if (values.remove(key) != null) { dirty = true; }
        return this;
    }

    public synchronized boolean dirty() { return dirty; }

    public synchronized void save() throws IOException {
        if (!dirty) { return; }
        Files.createDirectories(file.getParent());
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
            for (Map.Entry<String, String> entry : values.entrySet()) {
                writer.write(escape(entry.getKey(), true) + "=" + escape(entry.getValue(), false) + "\n");
            }
        }
        try { Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
        catch (AtomicMoveNotSupportedException exception) { Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING); }
        dirty = false;
    }

    private static String escape(String text, boolean key) {
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                case '=', ':', '#', '!' -> out.append('\\').append(c);
                case ' ' -> out.append(key || i == 0 ? "\\ " : " ");
                default -> {
                    if (c < 0x20 || c > 0x7e) { out.append(String.format("\\u%04x", (int) c)); }
                    else { out.append(c); }
                }
            }
        }
        return out.toString();
    }
}
