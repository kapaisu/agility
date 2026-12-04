package dev.agility.loader;

import dev.agility.api.Environment;
import java.io.IOException;
import java.io.InputStream;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.InvocationTargetException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.jar.JarFile;

public final class ServerLauncher {
    private static volatile Instrumentation instrumentation;

    private ServerLauncher() {}

    public static void agentmain(String arguments, Instrumentation value) { instrumentation = value; }

    public static void main(String[] arguments) {
        try { launch(arguments); }
        catch (Exception exception) {
            Throwable cause = exception instanceof InvocationTargetException invocation && invocation.getCause() != null
                    ? invocation.getCause() : exception;
            System.err.println("[Agility] Server failed to start: " + cause.getMessage());
            cause.printStackTrace(System.err);
            System.exit(1);
        }
    }

    static void launch(String[] arguments) throws Exception {
        Instrumentation current = instrumentation;
        if (current == null) {
            throw new IllegalStateException("Start the server with: java -jar agility-server-<version>.jar nogui");
        }
        Path bundle = Path.of(System.getProperty("agility.serverJar", "server.jar")).toAbsolutePath().normalize();
        if (!Files.isRegularFile(bundle)) {
            throw new IOException("Put an official Minecraft " + String.join(" or ", AdapterRegistry.serverVersions())
                    + " server.jar in " + bundle.getParent() + " or pass -Dagility.serverJar=<path>");
        }
        String version = bundleVersion(bundle);
        String requested = System.getProperty("agility.minecraft", "").trim();
        if (!requested.isEmpty() && !requested.equals(version)) {
            throw new IOException("agility.minecraft is " + requested + " but " + bundle.getFileName() + " is Minecraft " + version);
        }
        if (!AdapterRegistry.serverVersions().contains(version)) {
            throw new IOException(bundle.getFileName() + " is Minecraft " + version + "; this Agility supports servers for "
                    + String.join(", ", AdapterRegistry.serverVersions()));
        }
        System.setProperty("agility.minecraft", version);
        Path repository = Path.of(System.getProperty("bundlerRepoDir", ".")).toAbsolutePath().normalize();
        Unpacked server = unpack(bundle, repository, version);
        for (Path jar : server.classpath()) { current.appendToSystemClassLoaderSearch(new JarFile(jar.toFile())); }
        System.setProperty("agility.environment", "server");
        AgilityAgent.start(current, Environment.SERVER);
        ClassLoader system = ClassLoader.getSystemClassLoader();
        Thread.currentThread().setContextClassLoader(system);
        Class<?> main = Class.forName(server.mainClass(), true, system);
        main.getMethod("main", String[].class).invoke(null, (Object) arguments);
    }

    record Unpacked(String mainClass, List<Path> classpath) {}

    static String bundleVersion(Path bundle) throws IOException {
        try (JarFile jar = new JarFile(bundle.toFile())) {
            List<String[]> versions = list(jar, "META-INF/versions.list");
            if (versions.size() != 1) { throw new IOException(bundle.getFileName() + " lists " + versions.size() + " game versions"); }
            return versions.get(0)[1];
        }
    }

    static Unpacked unpack(Path bundle, Path repository, String version) throws IOException {
        try (JarFile jar = new JarFile(bundle.toFile())) {
            String mainClass = text(jar, "META-INF/main-class").trim();
            List<String[]> versions = list(jar, "META-INF/versions.list");
            if (versions.size() != 1 || !versions.get(0)[1].equals(version)) {
                throw new IOException(bundle.getFileName() + " is not the Minecraft " + version + " server");
            }
            List<Path> classpath = new ArrayList<>();
            classpath.add(extract(jar, "META-INF/versions/", versions.get(0), repository.resolve("versions")));
            for (String[] library : list(jar, "META-INF/libraries.list")) {
                classpath.add(extract(jar, "META-INF/libraries/", library, repository.resolve("libraries")));
            }
            return new Unpacked(mainClass, List.copyOf(classpath));
        }
    }

    private static String text(JarFile jar, String name) throws IOException {
        var entry = jar.getJarEntry(name);
        if (entry == null) { throw new IOException(Path.of(jar.getName()).getFileName() + " is not a Minecraft server bundle: missing " + name); }
        try (InputStream input = jar.getInputStream(entry)) { return new String(input.readAllBytes(), StandardCharsets.UTF_8); }
    }

    private static List<String[]> list(JarFile jar, String name) throws IOException {
        List<String[]> rows = new ArrayList<>();
        for (String line : text(jar, name).split("\n")) {
            if (line.isBlank()) { continue; }
            String[] row = line.trim().split("\t");
            if (row.length != 3 || !row[0].matches("[0-9a-f]{64}")) { throw new IOException("Malformed " + name + " entry: " + line); }
            rows.add(row);
        }
        return rows;
    }

    private static Path extract(JarFile jar, String prefix, String[] row, Path directory) throws IOException {
        Path target = directory.resolve(row[2]).normalize();
        if (!target.startsWith(directory)) { throw new IOException("Unsafe bundle path: " + row[2]); }
        if (Files.isRegularFile(target) && sha256(target).equals(row[0])) { return target; }
        var entry = jar.getJarEntry(prefix + row[2]);
        if (entry == null) { throw new IOException("Server bundle is missing " + prefix + row[2]); }
        Files.createDirectories(target.getParent());
        Path temporary = Files.createTempFile(target.getParent(), "agility-", ".tmp");
        try {
            String digest;
            try (InputStream input = jar.getInputStream(entry)) { digest = copy(input, temporary); }
            if (!digest.equals(row[0])) { throw new IOException("Checksum mismatch for " + row[2] + " in the server bundle"); }
            try { Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException exception) { Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temporary); }
        return target;
    }

    private static String copy(InputStream input, Path target) throws IOException {
        MessageDigest digest = sha256();
        try (DigestInputStream stream = new DigestInputStream(input, digest)) {
            Files.copy(stream, target, StandardCopyOption.REPLACE_EXISTING);
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static String sha256(Path file) throws IOException {
        try (InputStream input = Files.newInputStream(file)) {
            MessageDigest digest = sha256();
            byte[] buffer = new byte[65536];
            for (int read; (read = input.read(buffer)) > 0; ) { digest.update(buffer, 0, read); }
            return HexFormat.of().formatHex(digest.digest());
        }
    }

    private static MessageDigest sha256() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException exception) { throw new IllegalStateException(exception); }
    }
}
