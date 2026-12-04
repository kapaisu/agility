package dev.agility.tools;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

public final class Relocate {
    private Relocate() {}

    public static void main(String[] arguments) throws IOException {
        if (arguments.length < 4) { throw new IllegalArgumentException("Usage: Relocate FROM TO OUTPUT INPUT..."); }
        String from = arguments[0];
        String to = arguments[1];
        Path output = Path.of(arguments[2]);
        Remapper remapper = new Remapper(Opcodes.ASM9) {
            @Override public String map(String name) { return name.startsWith(from) ? to + name.substring(from.length()) : name; }
        };
        for (String input : List.of(arguments).subList(3, arguments.length)) {
            Path path = Path.of(input);
            if (Files.isDirectory(path)) {
                try (Stream<Path> files = Files.walk(path)) {
                    for (Path file : files.filter(Files::isRegularFile).toList()) {
                        write(output, path.relativize(file).toString().replace('\\', '/'), Files.readAllBytes(file), remapper);
                    }
                }
            } else {
                try (JarFile jar = new JarFile(path.toFile())) {
                    for (JarEntry entry : jar.stream().toList()) {
                        String name = entry.getName();
                        if (entry.isDirectory() || name.startsWith("META-INF/") || name.equals("module-info.class")) { continue; }
                        try (var stream = jar.getInputStream(entry)) { write(output, name, stream.readAllBytes(), remapper); }
                    }
                }
            }
        }
    }

    private static void write(Path output, String name, byte[] data, Remapper remapper) throws IOException {
        if (name.endsWith(".class")) {
            ClassWriter writer = new ClassWriter(0);
            new ClassReader(data).accept(new ClassRemapper(writer, remapper), 0);
            data = writer.toByteArray();
            name = remapper.map(name.substring(0, name.length() - 6)) + ".class";
        }
        Path target = output.resolve(name);
        Files.createDirectories(target.getParent());
        Files.write(target, data);
    }
}
