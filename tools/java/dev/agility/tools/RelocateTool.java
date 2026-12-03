package dev.agility.tools;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.jar.JarFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

public final class RelocateTool {
    private static final String SOURCE = "org/objectweb/asm/";
    private static final String TARGET = "dev/agility/internal/asm/";

    private RelocateTool() {}

    private static byte[] relocate(byte[] bytes) {
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(0);
        reader.accept(new ClassRemapper(writer, new Remapper(Opcodes.ASM9) {
            @Override public String map(String name) {
                return name.startsWith(SOURCE) ? TARGET + name.substring(SOURCE.length()) : name;
            }
        }), 0);
        return writer.toByteArray();
    }

    public static void main(String[] args) throws IOException {
        if (args.length < 2) { throw new IllegalArgumentException("RelocateTool output input..."); }
        Path output = Path.of(args[0]);
        if (Files.exists(output)) {
            try (var paths = Files.walk(output)) {
                for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) { Files.delete(path); }
            }
        }
        Files.createDirectories(output);
        Map<String, byte[]> entries = new TreeMap<>();
        for (int index = 1; index < args.length; index++) {
            Path input = Path.of(args[index]);
            if (Files.isDirectory(input)) {
                try (var paths = Files.walk(input)) {
                    for (Path file : paths.filter(Files::isRegularFile).sorted().toList()) {
                        String name = input.relativize(file).toString().replace('\\', '/');
                        entries.put(name, Files.readAllBytes(file));
                    }
                }
            } else {
                try (JarFile jar = new JarFile(input.toFile())) {
                    for (var item : jar.stream().filter(entry -> !entry.isDirectory()).toList()) {
                        if (item.getName().startsWith("META-INF/")) { continue; }
                        try (var stream = jar.getInputStream(item)) { entries.putIfAbsent(item.getName(), stream.readAllBytes()); }
                    }
                }
            }
        }
        for (var entry : entries.entrySet()) {
            String name = entry.getKey();
            if (name.equals("module-info.class")) { continue; }
            byte[] bytes = entry.getValue();
            if (name.endsWith(".class")) {
                bytes = relocate(bytes);
                name = new ClassReader(bytes).getClassName() + ".class";
            }
            Path destination = output.resolve(name).normalize();
            if (!destination.startsWith(output.normalize())) { throw new IOException("Invalid entry " + name); }
            Files.createDirectories(destination.getParent());
            Files.write(destination, bytes);
        }
    }
}
