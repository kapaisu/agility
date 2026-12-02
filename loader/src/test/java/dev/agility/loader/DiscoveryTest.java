package dev.agility.loader;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.*;

class DiscoveryTest {
    @TempDir Path directory;

    private ModDescriptor mod(String id, String... depends) {
        return new ModDescriptor(id, "1.0", "example.Mod", List.of(depends), directory.resolve(id + ".jar"));
    }

    @Test void dependencyOrderOverridesFilenameOrder() throws IOException {
        assertEquals(List.of("base", "middle", "addon"), ModDiscovery.resolve(List.of(
                mod("addon", "middle"), mod("base"), mod("middle", "base")))
                .stream().map(ModDescriptor::id).toList());
    }

    @Test void missingDependenciesDuplicatesAndCyclesFailClearly() {
        assertTrue(assertThrows(IOException.class,
                () -> ModDiscovery.resolve(List.of(mod("addon", "missing")))).getMessage().contains("missing"));
        assertTrue(assertThrows(IOException.class,
                () -> ModDiscovery.resolve(List.of(mod("base"), mod("base")))).getMessage().contains("Duplicate"));
        assertTrue(assertThrows(IOException.class,
                () -> ModDiscovery.resolve(List.of(mod("aa", "bb"), mod("bb", "aa")))).getMessage().contains("cycle"));
    }

    @Test void realJarMetadataIsReadAndValidated() throws IOException {
        Path jar = jar("good.jar", "id=test_mod\nversion=1.0\napi=1\nminecraft=1.21.11\n"
                + "environment=client\nentrypoint=example.TestMod\n");
        assertEquals("test_mod", ModDescriptor.read(jar).id());
        Path bad = jar("bad.jar", "id=test_mod\nversion=1.0\napi=2\nminecraft=1.21.11\n"
                + "environment=client\nentrypoint=example.TestMod\n");
        assertThrows(IOException.class, () -> ModDescriptor.read(bad));
    }

    @Test void foreignModJarIsRejected() throws IOException {
        Path jar = directory.resolve("fabric-mod.jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry("fabric.mod.json"));
            output.write("{}".getBytes(StandardCharsets.UTF_8));
            output.closeEntry();
        }
        assertTrue(assertThrows(IOException.class, () -> ModDescriptor.read(jar))
                .getMessage().contains("native Agility"));
    }

    private ModDescriptor described(String id, String version, String extra) throws IOException {
        return ModDescriptor.read(jar(id + ".jar", "id=" + id + "\nversion=" + version
                + "\napi=1\nminecraft=>=1.21.11 <1.22.0\nenvironment=client\nentrypoint=example.Mod\n" + extra));
    }

    @Test void dependencyRangesAndPresentOptionalDependenciesAreValidatedAndOrdered() throws IOException {
        var addon = described("addon", "1.0.0", "depends=base@>=1.2.0 <2.0.0\noptional=extra@^2.0.0\n");
        var base = described("base", "1.3.0", "");
        var extra = described("extra", "2.1.0", "");
        assertEquals(List.of("base", "extra", "addon"), ModDiscovery.resolve(List.of(addon, extra, base))
                .stream().map(ModDescriptor::id).toList());
        assertEquals(2, ModDiscovery.resolve(List.of(addon, base)).size());
        var old = described("base", "1.0.0", "");
        String error = assertThrows(IOException.class, () -> ModDiscovery.resolve(List.of(addon, old))).getMessage();
        assertTrue(error.contains("addon") && error.contains(">=1.2.0") && error.contains("installed 1.0.0"));
        var wrongOptional = described("extra", "3.0.0", "");
        assertThrows(IOException.class, () -> ModDiscovery.resolve(List.of(addon, base, wrongOptional)));
    }

    @Test void conflictsAndOptionalCyclesFailBeforeClassLoading() throws IOException {
        var addon = described("addon", "1.0.0", "conflicts=base@<2.0.0\n");
        var base = described("base", "1.0.0", "");
        assertTrue(assertThrows(IOException.class, () -> ModDiscovery.resolve(List.of(addon, base)))
                .getMessage().contains("conflicts"));
        var aa = described("aa", "1.0.0", "optional=bb\n");
        var bb = described("bb", "1.0.0", "depends=aa\n");
        assertThrows(IOException.class, () -> ModDiscovery.resolve(List.of(aa, bb)));
        assertThrows(IOException.class, () -> described("bad", "1.0.0", "depends=aa,aa@^1.0.0\n"));
        assertThrows(IOException.class, () -> described("bad", "1.0.0", "depends=aa\noptional=aa\n"));
    }

    private Path jar(String filename, String descriptor) throws IOException {
        Path jar = directory.resolve(filename);
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry(ModDescriptor.RESOURCE));
            output.write(descriptor.getBytes(StandardCharsets.ISO_8859_1));
            output.closeEntry();
        }
        return jar;
    }
}
