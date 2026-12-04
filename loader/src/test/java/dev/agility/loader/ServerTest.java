package dev.agility.loader;

import dev.agility.api.CommandSource;
import dev.agility.api.Environment;
import dev.agility.api.PlayerView;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import static org.junit.jupiter.api.Assertions.*;

class ServerTest {
    @TempDir Path directory;

    @Test void registrySelectsThePinnedServerAdapter() throws Exception {
        GameAdapter adapter = AdapterRegistry.select("1.21.11", Environment.SERVER, "official");
        assertEquals(Environment.SERVER, adapter.environment());
        assertEquals(List.of("net/minecraft/server/MinecraftServer", "bbz", "ee", "wu"), adapter.targets());
        assertEquals("a", adapter.method("server.tick").methodName());
        assertEquals("(Ljava/util/function/BooleanSupplier;)V", adapter.method("server.tick").descriptor());
        assertFalse(adapter.hasAlias("client.tick"));
        assertThrows(IllegalArgumentException.class, () -> adapter.method("client.tick"));
        assertThrows(IOException.class, () -> AdapterRegistry.select("1.20.1", Environment.SERVER, "official"));
    }

    @Test void serverHooksAreInsertedAtEverySite() throws Exception {
        GameAdapter adapter = AdapterRegistry.select("1.21.11", Environment.SERVER, "official");
        assertEquals(List.of("beforeTick", "afterTick", "afterTick", "stopping"), hooks(adapter.transform(fixture(
                "net/minecraft/server/MinecraftServer", "a", "(Ljava/util/function/BooleanSupplier;)V", 2, "x", "()V"))));
        assertEquals(List.of("joining", "joined", "leaving"), hooks(adapter.transform(fixture(
                "bbz", "a", "(Lwu;Laxg;Laxu;)V", 1, "b", "(Laxg;)V"))));
        assertEquals(List.of("commandsCreated"), hooks(adapter.transform(fixture("ee", "<init>", "(Lee$a;Ldz;)V", 1, null, null))));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> adapter.transform(fixture(
                "bbz", "a", "(Lwu;Laxg;Laxu;)V", 1, "renamed", "(Laxg;)V"))).getMessage().contains("removePlayer"));
    }

    @Test void serverCallbacksCommandsAndSchedulerRunOnTheServerThread() throws Exception {
        FakeServer server = new FakeServer();
        Engine engine = new Engine(1, server, directory, List.of());
        var context = engine.context("tools");
        assertEquals(Environment.SERVER, context.environment());
        assertSame(server, context.server());
        List<String> events = new ArrayList<>();
        context.onPlayerJoin("join", player -> events.add("join " + player.name()));
        context.onPlayerLeave("leave", player -> events.add("leave " + player.name()));
        context.onServerStopping("stop", () -> events.add("stop"));
        context.registerCommand("hello", 2, (source, arguments) -> source.reply("hi " + arguments));
        context.registerCommand("broken", (source, arguments) -> { throw new IllegalStateException("expected command failure"); });
        context.serverScheduler().execute(() -> events.add("scheduled"));
        PlayerView alex = new PlayerView(UUID.randomUUID(), "Alex", "minecraft:overworld", 0, 64, 0, 12);
        engine.tick();
        engine.playerJoined(alex);
        engine.playerLeaving(alex);
        engine.stopping();
        assertEquals(List.of("scheduled", "join Alex", "leave Alex", "stop"), events);
        assertEquals(List.of("hello", "broken"), server.installed);
        RecordingSource source = new RecordingSource();
        assertTrue(engine.commands().get(0).execute(source, "there"));
        assertFalse(engine.commands().get(1).execute(source, ""));
        assertFalse(engine.commands().get(1).execute(source, ""));
        assertEquals(List.of("hi there"), source.replies);
        assertEquals(2, source.failures.size());
        assertTrue(source.failures.get(0).contains("expected command failure"));
        assertTrue(engine.commands().get(1).enabled());
        assertEquals(2, engine.commands().get(0).permissionLevel());
        String report = engine.report();
        assertTrue(report.contains("\"name\": \"command/broken\", \"kind\": \"command\", \"intervalTicks\": null, \"calls\": 2"));
        assertTrue(report.contains("\"failures\": 2"));
    }

    @Test void commandRegistrationIsValidated() {
        FakeServer server = new FakeServer();
        Engine engine = new Engine(0, server, directory, List.of());
        var first = engine.context("first");
        var second = engine.context("second");
        first.registerCommand("home", (source, arguments) -> {});
        assertTrue(assertThrows(IllegalArgumentException.class, () -> second.registerCommand("home", (source, arguments) -> {}))
                .getMessage().contains("first"));
        assertThrows(IllegalArgumentException.class, () -> first.registerCommand("Bad Name", (source, arguments) -> {}));
        assertThrows(IllegalArgumentException.class, () -> first.registerCommand("op", 5, (source, arguments) -> {}));
        server.reject = true;
        assertThrows(IllegalArgumentException.class, () -> first.registerCommand("taken", (source, arguments) -> {}));
        assertEquals(List.of("home"), engine.commands().stream().map(ServerCommand::name).toList());
        server.reject = false;
        var subscription = first.registerCommand("later", (source, arguments) -> {});
        subscription.close();
        assertEquals(List.of("home"), engine.commands().stream().map(ServerCommand::name).toList());
    }

    @Test void sideSpecificApisFailClearly() {
        var server = new Engine(0, new FakeServer(), directory, List.of()).context("tools");
        assertThrows(UnsupportedOperationException.class, server::client);
        assertThrows(UnsupportedOperationException.class, server::clientScheduler);
        assertThrows(UnsupportedOperationException.class, () -> server.afterFrame("frame", () -> {}));
        assertThrows(UnsupportedOperationException.class, () -> server.onHud("hud", canvas -> {}));
        assertThrows(UnsupportedOperationException.class, () -> server.onWorldChange("world", present -> {}));
        var client = new Engine(0).context("tools");
        assertEquals(Environment.CLIENT, client.environment());
        assertThrows(UnsupportedOperationException.class, client::server);
        assertThrows(UnsupportedOperationException.class, client::serverScheduler);
        assertThrows(UnsupportedOperationException.class, () -> client.registerCommand("x", (source, arguments) -> {}));
        assertThrows(UnsupportedOperationException.class, () -> client.onPlayerJoin("join", player -> {}));
    }

    @Test void discoverySkipsModsForTheOtherSide() throws Exception {
        Path mods = Files.createDirectories(directory.resolve("mods"));
        descriptor(mods.resolve("client.jar"), "client_only", "client", "");
        descriptor(mods.resolve("server.jar"), "server_only", "server", "");
        descriptor(mods.resolve("both.jar"), "everywhere", "*", "");
        assertEquals(List.of("everywhere", "client_only"),
                ModDiscovery.discover(mods, "1.21.11", Environment.CLIENT).stream().map(ModDescriptor::id).toList());
        assertEquals(List.of("everywhere", "server_only"),
                ModDiscovery.discover(mods, "1.21.11", Environment.SERVER).stream().map(ModDescriptor::id).toList());
        Path wrong = descriptor(directory.resolve("wrong.jar"), "wrong_side", "server", "mappings=client\n");
        assertTrue(assertThrows(IOException.class, () -> ModDescriptor.read(wrong)).getMessage().contains("client mappings"));
        Path unknown = descriptor(directory.resolve("unknown.jar"), "unknown_side", "proxy", "");
        assertThrows(IOException.class, () -> ModDescriptor.read(unknown));
    }

    @Test void serverBundleIsUnpackedAndVerified() throws Exception {
        byte[] server = "server classes".getBytes(StandardCharsets.UTF_8);
        byte[] library = "library classes".getBytes(StandardCharsets.UTF_8);
        Path bundle = bundle("1.21.11", sha256(server), sha256(library), "com/example/lib.jar", server, library);
        Path repository = directory.resolve("repository");
        var unpacked = ServerLauncher.unpack(bundle, repository, "1.21.11");
        assertEquals("net.minecraft.server.Main", unpacked.mainClass());
        assertEquals(List.of(repository.resolve("versions/1.21.11/server-1.21.11.jar"), repository.resolve("libraries/com/example/lib.jar")),
                unpacked.classpath());
        assertArrayEquals(library, Files.readAllBytes(unpacked.classpath().get(1)));
        Files.writeString(unpacked.classpath().get(1), "tampered");
        ServerLauncher.unpack(bundle, repository, "1.21.11");
        assertArrayEquals(library, Files.readAllBytes(unpacked.classpath().get(1)));
        assertTrue(assertThrows(IOException.class, () -> ServerLauncher.unpack(bundle, repository, "1.21.10")).getMessage().contains("1.21.10"));
        Path corrupt = bundle("1.21.11", sha256(server), sha256(server), "com/example/lib.jar", server, library);
        assertTrue(assertThrows(IOException.class, () -> ServerLauncher.unpack(corrupt, directory.resolve("other"), "1.21.11"))
                .getMessage().contains("Checksum"));
        Path escape = bundle("1.21.11", sha256(server), sha256(library), "../escape.jar", server, library);
        assertTrue(assertThrows(IOException.class, () -> ServerLauncher.unpack(escape, directory.resolve("third"), "1.21.11"))
                .getMessage().contains("Unsafe"));
    }

    private Path bundle(String version, String serverHash, String libraryHash, String libraryPath, byte[] server, byte[] library) throws Exception {
        Path jar = Files.createTempFile(directory, "bundle-", ".jar");
        write(jar, Map.of(
                "META-INF/main-class", "net.minecraft.server.Main".getBytes(StandardCharsets.UTF_8),
                "META-INF/versions.list", (serverHash + "\t" + version + "\t" + version + "/server-" + version + ".jar\n").getBytes(StandardCharsets.UTF_8),
                "META-INF/libraries.list", (libraryHash + "\tcom.example:lib:1\t" + libraryPath + "\n").getBytes(StandardCharsets.UTF_8),
                "META-INF/versions/" + version + "/server-" + version + ".jar", server,
                "META-INF/libraries/" + libraryPath, library));
        return jar;
    }

    private static Path descriptor(Path jar, String id, String environment, String extra) throws IOException {
        write(jar, Map.of(ModDescriptor.RESOURCE, ("id=" + id + "\nversion=1.0\napi=1\nminecraft=1.21.11\nenvironment=" + environment
                + "\nentrypoint=example.Mod\n" + extra).getBytes(StandardCharsets.UTF_8)));
        return jar;
    }

    private static void write(Path jar, Map<String, byte[]> entries) throws IOException {
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            for (var entry : entries.entrySet()) {
                output.putNextEntry(new JarEntry(entry.getKey()));
                output.write(entry.getValue());
                output.closeEntry();
            }
        }
    }

    private static String sha256(byte[] data) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
    }

    private static byte[] fixture(String name, String first, String firstDescriptor, int returns, String second, String secondDescriptor) {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, name, null, "java/lang/Object", null);
        method(writer, first, firstDescriptor, returns);
        if (second != null) { method(writer, second, secondDescriptor, 1); }
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static void method(ClassWriter writer, String name, String descriptor, int returns) {
        MethodVisitor method = writer.visitMethod(Opcodes.ACC_PUBLIC, name, descriptor, null, null);
        method.visitCode();
        if (name.equals("<init>")) {
            method.visitVarInsn(Opcodes.ALOAD, 0);
            method.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        }
        for (int index = 1; index < returns; index++) {
            org.objectweb.asm.Label next = new org.objectweb.asm.Label();
            method.visitInsn(Opcodes.ICONST_0);
            method.visitJumpInsn(Opcodes.IFNE, next);
            method.visitInsn(Opcodes.RETURN);
            method.visitLabel(next);
        }
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(0, 0);
        method.visitEnd();
    }

    private static List<String> hooks(byte[] transformed) {
        List<String> calls = new ArrayList<>();
        new ClassReader(transformed).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override public void visitMethodInsn(int opcode, String owner, String method, String desc, boolean isInterface) {
                        if (owner.equals(ServerAdapter.HOOKS)) { calls.add(method); }
                    }
                };
            }
        }, 0);
        return calls;
    }

    private static final class RecordingSource implements CommandSource {
        final List<String> replies = new ArrayList<>();
        final List<String> failures = new ArrayList<>();
        @Override public String name() { return "Server"; }
        @Override public Optional<UUID> player() { return Optional.empty(); }
        @Override public boolean hasPermission(int level) { return true; }
        @Override public void reply(String message) { replies.add(message); }
        @Override public void fail(String message) { failures.add(message); }
    }

    private static final class FakeServer implements ServerBridge {
        final List<String> installed = new ArrayList<>();
        boolean reject;
        @Override public long tickCount() { return 0; }
        @Override public double averageTickMillis() { return 0; }
        @Override public int playerCount() { return 0; }
        @Override public int maxPlayers() { return 20; }
        @Override public String motd() { return ""; }
        @Override public List<PlayerView> players() { return List.of(); }
        @Override public Optional<PlayerView> player(UUID id) { return Optional.empty(); }
        @Override public Optional<PlayerView> player(String name) { return Optional.empty(); }
        @Override public void broadcast(String message) {}
        @Override public boolean message(UUID player, String message) { return false; }
        @Override public boolean kick(UUID player, String reason) { return false; }
        @Override public void runCommand(String command) {}
        @Override public PlayerView view(Object player) { return (PlayerView) player; }
        @Override public void install(ServerCommand command) {
            if (reject) { throw new IllegalArgumentException("/" + command.name() + " conflicts with an existing command"); }
            installed.add(command.name());
        }
        @Override public void installAll(Object commands, List<ServerCommand> registered) {}
    }
}
