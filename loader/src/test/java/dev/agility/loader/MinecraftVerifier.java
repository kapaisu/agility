package dev.agility.loader;

import java.nio.file.Path;
import java.util.jar.JarFile;

public final class MinecraftVerifier {
    private MinecraftVerifier() {}

    public static void main(String[] arguments) throws Exception {
        if (arguments.length < 1 || arguments.length > 3) {
            throw new IllegalArgumentException("Supply a vanilla Minecraft client or server JAR, then optionally its version and side");
        }
        String version = arguments.length > 1 ? arguments[1] : AdapterRegistry.DEFAULT_VERSION;
        dev.agility.api.Environment side = arguments.length > 2 && arguments[2].equals("server")
                ? dev.agility.api.Environment.SERVER : dev.agility.api.Environment.CLIENT;
        GameAdapter adapter = AdapterRegistry.select(version, side, "official");
        try (JarFile jar = new JarFile(Path.of(arguments[0]).toFile())) {
            for (String target : adapter.targets()) {
                var entry = jar.getJarEntry(target + ".class");
                if (entry == null) { throw new IllegalArgumentException("Missing " + side.name().toLowerCase() + " class " + target); }
                try (var input = jar.getInputStream(entry)) {
                    byte[] original = input.readAllBytes();
                    byte[] transformed = adapter.transform(original);
                    System.out.println("Verified Minecraft " + version + " " + side.name().toLowerCase() + " hook " + target + ": "
                            + original.length + " -> " + transformed.length + " bytes");
                }
            }
        }
    }
}
