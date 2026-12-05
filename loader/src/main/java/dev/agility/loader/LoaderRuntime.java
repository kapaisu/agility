package dev.agility.loader;

import dev.agility.api.AgilityMod;
import dev.agility.api.ClientAccess;
import dev.agility.api.Environment;
import dev.agility.api.ui.Canvas;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

final class LoaderRuntime {
    private final List<ModDescriptor> mods;
    private final int sampleEvery;
    private final ModLayer layer;
    private final Path report;
    private final Environment environment;
    private final HookRegistry hooks;
    private volatile Engine engine;
    private ServerBridge server;
    private boolean initialized;

    LoaderRuntime(List<ModDescriptor> mods, ModLayer layer, int sampleEvery, Path report) {
        this(mods, layer, sampleEvery, report, Environment.CLIENT, new HookRegistry());
    }

    LoaderRuntime(List<ModDescriptor> mods, ModLayer layer, int sampleEvery, Path report, Environment environment, HookRegistry hooks) {
        this.mods = List.copyOf(mods);
        this.layer = layer;
        this.sampleEvery = sampleEvery;
        this.report = report;
        this.environment = environment;
        this.hooks = hooks;
    }

    void tick() {
        if (!initialized) {
            if (environment == Environment.SERVER) { return; }
            initialize(clientBridge());
        }
        engine.tick();
    }

    void beforeServerTick(Object minecraftServer) {
        if (initialized) { return; }
        try {
            server = (ServerBridge) Class.forName("dev.agility.bridge.server.GameServer")
                    .getConstructor(Object.class).newInstance(minecraftServer);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Cannot initialize the Minecraft server bridge", exception);
        }
        initialize(null);
    }

    void serverStopping() {
        if (initialized) { engine.stopping(); }
    }

    void playerJoined(Object player) {
        if (initialized) { engine.playerJoined(server.view(player)); }
    }

    void playerLeaving(Object player) {
        if (initialized) { engine.playerLeaving(server.view(player)); }
    }

    void commandsCreated(Object commands) {
        Engine current = engine;
        if (current != null && server != null) { server.installAll(commands, current.commands()); }
    }

    void frame() {
        Engine current = engine;
        if (initialized && current != null) { current.frame(); }
    }

    void hud(Canvas canvas) {
        if (initialized) { engine.hud(canvas); }
    }

    boolean key(int key, int scancode, int action, int modifiers) {
        return initialized && engine.key(key, scancode, action, modifiers);
    }

    boolean packet(Object connection, Object packet, boolean outbound) {
        Engine current = engine;
        return current != null && current.events.packet(connection, packet, outbound);
    }
    void worldRender(Object renderer, Object camera) {
        Engine current = engine;
        if (current != null) { current.events.world(renderer, camera); }
    }
    void entityRender(Object state, Object camera, double x, double y, double z, Object pose, Object collector) {
        Engine current = engine;
        if (current != null) { current.events.entity(state, camera, x, y, z, pose, collector); }
    }

    private static ClientAccess clientBridge() {
        if (ClassLoader.getSystemResource("net/minecraft/client/main/Main.class") == null) { return null; }
        try {
            return (ClientAccess) Class.forName("dev.agility.bridge.GameClient").getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Cannot initialize the Minecraft UI bridge", exception);
        }
    }

    private void initialize(ClientAccess client) {
        Path configuration = report.getParent().resolve("config");
        List<dev.agility.api.ModInfo> installed = mods.stream().map(mod -> new dev.agility.api.ModInfo(mod.id(), mod.version())).toList();
        Engine current = server == null ? new Engine(sampleEvery, client, configuration, installed)
                : new Engine(sampleEvery, server, configuration, installed);
        for (ModDescriptor mod : mods) {
            Thread thread = Thread.currentThread();
            ClassLoader previous = thread.getContextClassLoader();
            try {
                thread.setContextClassLoader(layer.loader(mod.id()));
                Class<?> type = Class.forName(mod.entrypoint(), true, layer.loader(mod.id()));
                if (!AgilityMod.class.isAssignableFrom(type)) {
                    throw new IllegalArgumentException("Entrypoint must implement " + AgilityMod.class.getName());
                }
                var source = type.getProtectionDomain().getCodeSource();
                if (source == null || !Path.of(source.getLocation().toURI()).toRealPath().equals(mod.jar().toRealPath())) {
                    throw new IllegalArgumentException("Entrypoint came from a different JAR: " + mod.entrypoint());
                }
                AgilityMod instance = (AgilityMod) type.getDeclaredConstructor().newInstance();
                instance.onInitialize(current.context(mod.id(), layer.loader(mod.id())));
                System.out.println("[Agility] Initialized " + mod.id() + " " + mod.version());
            } catch (Exception exception) {
                throw new IllegalStateException("Failed to initialize Agility mod " + mod.id(), exception);
            } finally { thread.setContextClassLoader(previous); }
        }
        engine = current;
        initialized = true;
    }

    void shutdown() {
        Engine current = engine;
        if (current != null) { current.saveConfigs(); }
        writeReport();
        try { layer.close(); }
        catch (IOException exception) { System.err.println("[Agility] Cannot close mod JARs: " + exception.getMessage()); }
    }

    void writeReport() {
        Engine current = engine;
        String json = current == null
                ? "{\"schema\":1,\"status\":\"" + environment.name().toLowerCase(java.util.Locale.ROOT) + " did not complete initialization\",\"callbacks\":[]}\n"
                : current.report(hooks.profiles());
        try {
            Files.createDirectories(report.getParent());
            Path temporary = Files.createTempFile(report.getParent(), "profile-", ".tmp");
            try {
                Files.writeString(temporary, json, StandardCharsets.UTF_8);
                try {
                    Files.move(temporary, report, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException exception) {
                    Files.move(temporary, report, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally { Files.deleteIfExists(temporary); }
            System.out.println("[Agility] Callback report: " + report);
        } catch (IOException exception) {
            System.err.println("[Agility] Cannot write callback report: " + exception.getMessage());
        }
    }
}
