package dev.agility.loader;

import dev.agility.api.AgilityMod;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import static org.junit.jupiter.api.Assertions.*;

class ModLayerTest {
    @TempDir Path directory;

    private ModDescriptor mod(String id, Map<String, Integer> classes, String... depends) throws IOException {
        Path file = directory.resolve(id + ".jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(file))) {
            for (var entry : classes.entrySet()) {
                ClassWriter writer = new ClassWriter(0);
                writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, entry.getKey().replace('.', '/'), null, "java/lang/Object", null);
                var method = writer.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "value", "()I", null, null);
                method.visitCode(); method.visitLdcInsn(entry.getValue()); method.visitInsn(Opcodes.IRETURN);
                method.visitMaxs(1, 0); method.visitEnd(); writer.visitEnd();
                output.putNextEntry(new JarEntry(entry.getKey().replace('.', '/') + ".class"));
                output.write(writer.toByteArray()); output.closeEntry();
            }
            output.putNextEntry(new JarEntry("private.txt"));
            output.write(id.getBytes(java.nio.charset.StandardCharsets.UTF_8)); output.closeEntry();
        }
        return new ModDescriptor(id, "1.0", classes.keySet().stream().sorted().findFirst().orElseThrow(), List.of(depends), file);
    }

    @Test void unrelatedModsCanUseDifferentVersionsOfTheSamePrivateLibrary() throws Exception {
        var aa = mod("aa", Map.of("privatepkg.Shared", 1));
        var bb = mod("bb", Map.of("privatepkg.Shared", 2));
        try (ModLayer layer = new ModLayer(List.of(aa, bb))) {
            Class<?> left = layer.loader("aa").loadClass("privatepkg.Shared");
            Class<?> right = layer.loader("bb").loadClass("privatepkg.Shared");
            assertNotSame(left, right);
            assertEquals(1, left.getMethod("value").invoke(null));
            assertEquals(2, right.getMethod("value").invoke(null));
            assertSame(AgilityMod.class, layer.loader("aa").loadClass(AgilityMod.class.getName()));
            assertThrows(ClassNotFoundException.class, () -> Class.forName("privatepkg.Shared"));
            try (var input = layer.loader("bb").getResourceAsStream("private.txt")) {
                assertNotNull(input);
                assertEquals("bb", new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
            }
        }
    }

    @Test void onlyDeclaredDependencyClassesAreVisibleAndKeepTheirIdentity() throws Exception {
        var base = mod("base", Map.of("shared.Base", 3));
        var addon = mod("addon", Map.of("addon.Entry", 4), "base");
        var unrelated = mod("other", Map.of("other.Entry", 5));
        try (ModLayer layer = new ModLayer(List.of(base, addon, unrelated))) {
            assertSame(layer.loader("base").loadClass("shared.Base"), layer.loader("addon").loadClass("shared.Base"));
            assertThrows(ClassNotFoundException.class, () -> layer.loader("other").loadClass("shared.Base"));
            assertThrows(ClassNotFoundException.class, () -> layer.loader("base").loadClass("addon.Entry"));
        }
    }

    @Test void ambiguousDependencyLibrariesAreRejectedButSharedTransitiveProvidersWork() throws Exception {
        var aa = mod("aa", Map.of("shared.Library", 1));
        var bb = mod("bb", Map.of("shared.Library", 2));
        var addon = mod("addon", Map.of("addon.Entry", 0), "aa", "bb");
        assertTrue(assertThrows(IOException.class, () -> new ModLayer(List.of(aa, bb, addon)))
                .getMessage().contains("shared.Library"));
        var middle = mod("middle", Map.of("middle.Entry", 1), "aa");
        var diamond = mod("diamond", Map.of("diamond.Entry", 1), "middle", "aa");
        try (ModLayer layer = new ModLayer(List.of(aa, middle, diamond))) {
            assertSame(layer.loader("aa").loadClass("shared.Library"), layer.loader("diamond").loadClass("shared.Library"));
        }
        var shadow = mod("shadow", Map.of("shared.Library", 7), "aa");
        assertThrows(IOException.class, () -> new ModLayer(List.of(aa, shadow)));
    }

    @Test void bundledApiAndMinecraftClassesAreRejected() throws IOException {
        var api = mod("bad_api", Map.of("dev.agility.api.AgilityMod", 1));
        assertTrue(assertThrows(IOException.class, () -> new ModLayer(List.of(api))).getMessage().contains("reserved/runtime"));
        var game = mod("bad_game", Map.of("gfj", 1));
        assertThrows(IOException.class, () -> new ModLayer(List.of(game)));
    }
}
