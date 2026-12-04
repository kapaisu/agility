package dev.agility.tools;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

import java.io.IOException;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Properties;
import java.util.TreeMap;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;

public final class RemapTool {
    private final Map<String, String> classes = new HashMap<>();
    private final Map<String, String> inverseClasses = new HashMap<>();
    private final Map<String, String> methods = new HashMap<>();
    private final Map<String, String> fields = new HashMap<>();
    private final Map<String, List<String>> parents = new HashMap<>();
    private final Map<String, String> resolvedMethods = new HashMap<>();
    private final Map<String, String> resolvedFields = new HashMap<>();

    private RemapTool(Path mappings, boolean toOfficial) throws IOException {
        List<String> lines = Files.readAllLines(mappings);
        Map<String, String> namedToOfficial = new HashMap<>();
        for (String line : lines) {
            if (!line.isBlank() && !line.startsWith(" ") && !line.startsWith("#")) {
                String[] pair = line.substring(0, line.length() - 1).split(" -> ");
                namedToOfficial.put(pair[0].replace('.', '/'), pair[1].replace('.', '/'));
            }
        }
        namedToOfficial.forEach((named, official) -> classes.put(toOfficial ? named : official, toOfficial ? official : named));
        classes.forEach((source, target) -> inverseClasses.put(target, source));
        String owner = null;
        for (String line : lines) {
            if (line.isBlank() || line.startsWith("#")) { continue; }
            if (!line.startsWith(" ")) {
                owner = line.substring(0, line.indexOf(" -> ")).replace('.', '/');
                continue;
            }
            String[] pair = line.trim().split(" -> ");
            if (pair.length != 2 || owner == null) { continue; }
            String left = pair[0].replaceFirst("^\\d+:\\d+:", "");
            int open = left.indexOf('(');
            String sourceOwner = toOfficial ? owner : namedToOfficial.get(owner);
            if (open >= 0) {
                int space = left.lastIndexOf(' ', open);
                String named = left.substring(space + 1, open);
                String arguments = left.substring(open + 1, left.indexOf(')', open));
                StringBuilder descriptor = new StringBuilder("(");
                if (!arguments.isEmpty()) {
                    for (String argument : arguments.split(",")) { descriptor.append(descriptor(argument)); }
                }
                descriptor.append(')').append(descriptor(left.substring(0, space)));
                String desc = toOfficial ? descriptor.toString() : mapDescriptor(descriptor.toString(), namedToOfficial);
                methods.put(sourceOwner + "." + (toOfficial ? named : pair[1]) + desc, toOfficial ? pair[1] : named);
            } else {
                int space = left.lastIndexOf(' ');
                String named = left.substring(space + 1);
                String desc = descriptor(left.substring(0, space));
                if (!toOfficial) { desc = mapDescriptor(desc, namedToOfficial); }
                fields.put(sourceOwner + "." + (toOfficial ? named : pair[1]) + desc, toOfficial ? pair[1] : named);
            }
        }
    }

    private static String descriptor(String type) {
        if (type.endsWith("[]")) { return "[" + descriptor(type.substring(0, type.length() - 2)); }
        return switch (type) {
            case "void" -> "V"; case "boolean" -> "Z"; case "byte" -> "B"; case "char" -> "C";
            case "short" -> "S"; case "int" -> "I"; case "float" -> "F"; case "long" -> "J";
            case "double" -> "D"; default -> "L" + type.replace('.', '/') + ";";
        };
    }

    private static String mapDescriptor(String descriptor, Map<String, String> names) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < descriptor.length(); i++) {
            char c = descriptor.charAt(i);
            result.append(c);
            if (c == 'L') {
                int end = descriptor.indexOf(';', i);
                String type = descriptor.substring(i + 1, end);
                result.append(names.getOrDefault(type, type)).append(';');
                i = end;
            }
        }
        return result.toString();
    }

    private void hierarchy(byte[] bytes, boolean translateNames) {
        ClassReader reader = new ClassReader(bytes);
        List<String> chain = new ArrayList<>();
        if (reader.getSuperName() != null) { chain.add(reader.getSuperName()); }
        chain.addAll(List.of(reader.getInterfaces()));
        if (translateNames) {
            parents.put(inverseClasses.getOrDefault(reader.getClassName(), reader.getClassName()),
                    chain.stream().map(name -> inverseClasses.getOrDefault(name, name)).toList());
        } else { parents.put(reader.getClassName(), chain); }
    }

    private String member(Map<String, String> mappings, String owner, String name, String desc, Set<String> visited) {
        if (!visited.add(owner)) { return null; }
        String value = mappings.get(owner + "." + name + desc);
        if (value != null) { return value; }
        for (String parent : parents.getOrDefault(owner, List.of())) {
            value = member(mappings, parent, name, desc, visited);
            if (value != null) { return value; }
        }
        return null;
    }

    private byte[] remap(byte[] bytes) {
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(0);
        reader.accept(new ClassRemapper(writer, new Remapper(Opcodes.ASM9) {
            @Override public String map(String name) { return classes.getOrDefault(name, name); }

            @Override public String mapMethodName(String owner, String name, String desc) {
                if (name.startsWith("<")) { return name; }
                return resolvedMethods.computeIfAbsent(owner + "." + name + desc, key -> {
                    String value = member(methods, owner, name, desc, new HashSet<>());
                    return value == null ? name : value;
                });
            }

            @Override public String mapFieldName(String owner, String name, String desc) {
                return resolvedFields.computeIfAbsent(owner + "." + name + desc, key -> {
                    String value = member(fields, owner, name, desc, new HashSet<>());
                    return value == null ? name : value;
                });
            }
        }), 0);
        return writer.toByteArray();
    }

    private byte[] targets(byte[] bytes) throws IOException {
        Properties source = new Properties();
        source.load(new ByteArrayInputStream(bytes));
        for (String key : source.stringPropertyNames().stream().sorted().toList()) {
            if (!key.endsWith(".owner")) { continue; }
            String prefix = key.substring(0, key.length() - 6);
            String owner = source.getProperty(key).replace('.', '/');
            String name = source.getProperty(prefix + ".name");
            String desc = source.getProperty(prefix + ".descriptor");
            String kind = source.getProperty(prefix + ".kind", "method");
            if (name == null || desc == null || (!kind.equals("method") && !kind.equals("field"))) {
                throw new IOException("Incomplete mapping target: " + prefix);
            }
            String mapped = member(kind.equals("field") ? fields : methods, owner, name, desc, new HashSet<>());
            if (owner.startsWith("net/minecraft/") && (!classes.containsKey(owner) || mapped == null)) {
                throw new IOException("Unknown Minecraft mapping target " + prefix + ": " + owner + "." + name + desc);
            }
            source.setProperty(key, classes.getOrDefault(owner, owner).replace('/', '.'));
            source.setProperty(prefix + ".name", mapped == null ? name : mapped);
            source.setProperty(prefix + ".descriptor", mapDescriptor(desc, classes));
        }
        return properties(source);
    }

    private static byte[] properties(Properties source) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        source.store(output, null);
        String result = output.toString(java.nio.charset.StandardCharsets.ISO_8859_1).lines()
                .filter(line -> !line.startsWith("#")).sorted().collect(java.util.stream.Collectors.joining("\n", "", "\n"));
        return result.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
    }

    public static void main(String[] arguments) throws IOException {
        if (arguments.length < 5 || arguments.length > 6 || (!arguments[0].equals("named") && !arguments[0].equals("official"))
                || (arguments.length == 6 && !arguments[5].equals("client") && !arguments[5].equals("server"))) {
            throw new IllegalArgumentException("named|official mappings.txt game.jar input output [client|server]");
        }
        String side = arguments.length == 6 ? arguments[5] : "client";
        boolean toOfficial = arguments[0].equals("official");
        RemapTool tool = new RemapTool(Path.of(arguments[1]), toOfficial);
        try (JarFile game = new JarFile(arguments[2])) {
            for (JarEntry entry : game.stream().filter(entry -> entry.getName().endsWith(".class")).toList()) {
                try (var input = game.getInputStream(entry)) { tool.hierarchy(input.readAllBytes(), toOfficial); }
            }
            Path input = Path.of(arguments[3]);
            Path output = Path.of(arguments[4]);
            if (toOfficial) {
                Map<String, byte[]> entries = new TreeMap<>();
                if (Files.isDirectory(input)) {
                    try (var stream = Files.walk(input)) {
                        for (Path file : stream.filter(Files::isRegularFile).sorted().toList()) {
                            entries.put(input.relativize(file).toString().replace('\\', '/'), Files.readAllBytes(file));
                        }
                    }
                } else {
                    try (JarFile mod = new JarFile(input.toFile())) {
                        for (JarEntry entry : mod.stream().filter(item -> !item.isDirectory()).toList()) {
                            try (var stream = mod.getInputStream(entry)) { entries.put(entry.getName(), stream.readAllBytes()); }
                        }
                    }
                }
                for (var entry : entries.entrySet()) {
                    if (entry.getKey().endsWith(".class")) { tool.hierarchy(entry.getValue(), false); }
                }
                Map<String, byte[]> remapped = new TreeMap<>();
                for (var entry : entries.entrySet()) {
                    String name = entry.getKey(); byte[] bytes = entry.getValue();
                    if (name.matches("META-INF/.*\\.(SF|RSA|DSA)") || name.equals("META-INF/INDEX.LIST")) { continue; }
                    if (name.endsWith(".class")) {
                        bytes = tool.remap(bytes);
                        name = new ClassReader(bytes).getClassName() + ".class";
                    } else if (name.equals("agility.targets.properties")) { bytes = tool.targets(bytes); }
                    else if (name.equals("agility.mod.properties")) {
                        Properties descriptor = new Properties(); descriptor.load(new ByteArrayInputStream(bytes));
                        descriptor.setProperty("namespace", "official"); descriptor.setProperty("mappings", side); bytes = properties(descriptor);
                    }
                    if (remapped.putIfAbsent(name, bytes) != null) { throw new IOException("Remap output collision: " + name); }
                }
                if (output.toString().endsWith(".jar")) {
                    Files.createDirectories(output.toAbsolutePath().getParent());
                    Path temporary = Files.createTempFile(output.toAbsolutePath().getParent(), "remap-", ".jar.tmp");
                    try {
                        try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(temporary))) {
                            for (var entry : remapped.entrySet()) {
                                JarEntry item = new JarEntry(entry.getKey()); item.setTime(0);
                                jar.putNextEntry(item); jar.write(entry.getValue()); jar.closeEntry();
                            }
                        }
                        Files.move(temporary, output, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    } finally { Files.deleteIfExists(temporary); }
                } else {
                    for (var entry : remapped.entrySet()) {
                        Path destination = output.resolve(entry.getKey()).normalize();
                        if (!destination.startsWith(output.normalize())) { throw new IOException("Invalid output entry " + entry.getKey()); }
                        Files.createDirectories(destination.getParent()); Files.write(destination, entry.getValue());
                    }
                }
            } else {
                Files.createDirectories(output.getParent());
                try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(output))) {
                    for (JarEntry entry : game.stream().filter(entry -> entry.getName().endsWith(".class") && !entry.getName().equals("module-info.class")).toList()) {
                        try (var stream = game.getInputStream(entry)) {
                            byte[] bytes = tool.remap(stream.readAllBytes());
                            JarEntry mapped = new JarEntry(new ClassReader(bytes).getClassName() + ".class"); mapped.setTime(0);
                            jar.putNextEntry(mapped); jar.write(bytes); jar.closeEntry();
                        }
                    }
                }
            }
        }
        System.out.println("Minecraft mappings: " + arguments[0] + " -> " + arguments[4]);
    }
}
