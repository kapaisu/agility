package dev.agility.loader;

import java.nio.file.Path;
import java.util.jar.JarFile;

/** Optional check against genuine game bytecode, supplied locally and never redistributed. */
public final class MinecraftVerifier {
    private MinecraftVerifier() {}

    public static void main(String[] arguments) throws Exception {
        if (arguments.length != 1) { throw new IllegalArgumentException("Supply a vanilla Minecraft 1.21.11 client JAR"); }
        MinecraftAdapter adapter = new MinecraftAdapter("official");
        try (JarFile jar = new JarFile(Path.of(arguments[0]).toFile())) {
            for (String target : adapter.targets()) {
                var entry = jar.getJarEntry(target + ".class");
                if (entry == null) { throw new IllegalArgumentException("Missing client class " + target); }
                try (var input = jar.getInputStream(entry)) {
                    byte[] original = input.readAllBytes();
                    byte[] transformed = adapter.transform(original);
                    System.out.println("Verified Minecraft " + MinecraftAdapter.VERSION + " hook " + target + ": "
                            + original.length + " -> " + transformed.length + " bytes");
                }
            }
        }
    }
}
