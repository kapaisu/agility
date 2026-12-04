package dev.agility.loader;

import java.io.IOException;
import java.io.InputStream;
import java.lang.instrument.Instrumentation;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.jar.JarFile;

final class Bridges {
    static final String RESOURCE = "META-INF/agility/bridges/";

    private Bridges() {}

    static Path install(Instrumentation instrumentation, String version, Path directory) throws IOException {
        byte[] bridge;
        try (InputStream input = Bridges.class.getClassLoader().getResourceAsStream(RESOURCE + version + ".jar")) {
            if (input == null) { return null; }
            bridge = input.readAllBytes();
        }
        String digest = HexFormat.of().formatHex(sha256(bridge)).substring(0, 16);
        Path folder = Files.createDirectories(directory.resolve("bridges"));
        Path target = folder.resolve(version + "-" + digest + ".jar");
        if (!Files.isRegularFile(target) || Files.size(target) != bridge.length) {
            Path temporary = Files.createTempFile(folder, "bridge-", ".tmp");
            try {
                Files.write(temporary, bridge);
                try { Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
                catch (AtomicMoveNotSupportedException exception) { Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING); }
            } finally { Files.deleteIfExists(temporary); }
        }
        try (var stale = Files.newDirectoryStream(folder, version + "-*.jar")) {
            for (Path file : stale) {
                if (!file.equals(target)) {
                    try { Files.deleteIfExists(file); } catch (IOException ignored) { System.err.println("[Agility] Cannot remove old bridge " + file); }
                }
            }
        }
        instrumentation.appendToSystemClassLoaderSearch(new JarFile(target.toFile()));
        return target;
    }

    private static byte[] sha256(byte[] data) {
        try { return MessageDigest.getInstance("SHA-256").digest(data); }
        catch (NoSuchAlgorithmException exception) { throw new IllegalStateException(exception); }
    }
}
