package dev.agility.loader;

import dev.agility.api.AgilityMod;
import dev.agility.api.ClientAccess;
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
    private volatile Engine engine;
    private boolean initialized;

    LoaderRuntime(List<ModDescriptor> mods, ModLayer layer, int sampleEvery, Path report) {
        this.mods = List.copyOf(mods);
        this.layer = layer;
        this.sampleEvery = sampleEvery;
        this.report = report;
    }

    void tick() {
        if (!initialized) { initialize(); }
        engine.tick();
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

    private void initialize() {
        ClientAccess client = null;
        if (ClassLoader.getSystemResource("net/minecraft/client/main/Main.class") != null) {
            try {
                client = (ClientAccess) Class.forName("dev.agility.bridge.GameClient").getDeclaredConstructor().newInstance();
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("Cannot initialize the Minecraft UI bridge", exception);
            }
        }
        Engine current = new Engine(sampleEvery, client, report.getParent().resolve("config"),
                mods.stream().map(mod -> new dev.agility.api.ModInfo(mod.id(), mod.version())).toList());
        for (ModDescriptor mod : mods) {
            Thread thread = Thread.currentThread();
            ClassLoader previous = thread.getContextClassLoader();
            try {
                thread.setContextClassLoader(layer.loader(mod.id()));
                Class<?> type = Class.forName(mod.entrypoint(), true, layer.loader(mod.id()));
                if (!AgilityMod.class.isAssignableFrom(type)) {
                    throw new IllegalArgumentException("Entrypoint must implement " + AgilityMod.class.getName());
                }
                // Prevent a duplicate entrypoint in another JAR or the game classpath from winning silently.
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
        writeReport();
        try { layer.close(); }
        catch (IOException exception) { System.err.println("[Agility] Cannot close mod JARs: " + exception.getMessage()); }
    }

    void writeReport() {
        Engine current = engine;
        String json = current == null
                ? "{\"schema\":1,\"status\":\"client did not complete initialization\",\"callbacks\":[]}\n"
                : current.report();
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
