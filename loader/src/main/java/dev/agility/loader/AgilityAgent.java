package dev.agility.loader;

import java.io.IOException;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.ProtectionDomain;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Independent startup agent; no Fabric, Quilt, Forge or NeoForge dependency. */
public final class AgilityAgent {
    private AgilityAgent() {}

    public static void premain(String arguments, Instrumentation instrumentation) throws IOException {
        String version = System.getProperty("agility.minecraft", AdapterRegistry.DEFAULT_VERSION);
        MinecraftAdapter adapter = AdapterRegistry.select(version, System.getProperty("agility.namespace", "official"));
        GameEnvironment.select(adapter);
        Path game = Path.of(System.getProperty("agility.gameDir", ".")).toAbsolutePath().normalize();
        int sampleEvery;
        try { sampleEvery = Integer.parseInt(System.getProperty("agility.profileEvery", "64")); }
        catch (NumberFormatException exception) {
            throw new IllegalArgumentException("agility.profileEvery must be an integer >= 0", exception);
        }
        if (sampleEvery < 0) { throw new IllegalArgumentException("agility.profileEvery must be >= 0"); }
        Path agility = game.resolve("agility");
        Files.createDirectories(agility);
        List<ModDescriptor> mods = ModDiscovery.discover(agility.resolve("mods"), version);
        ModLayer layer = new ModLayer(mods);
        HookRegistry hooks = new HookRegistry();
        ClassFileTransformer bootstrapGuard = new ClassFileTransformer() {
            @Override public byte[] transform(ClassLoader loader, String name, Class<?> redefined,
                                               ProtectionDomain domain, byte[] bytes) {
                if (name != null && adapter.targets().contains(name)) {
                    System.err.println("[Agility] Bootstrap must not load Minecraft classes: " + name);
                    return new byte[0];
                }
                return null;
            }
        };
        instrumentation.addTransformer(bootstrapGuard);
        try {
            hooks.bootstrap(mods, layer, adapter);
            for (String conflict : hooks.conflicts()) { System.err.println("[Agility] Compatibility: " + conflict); }
            hooks.freeze();
            Set<String> targets = new LinkedHashSet<>(adapter.targets());
            targets.addAll(hooks.targets());
            for (Class<?> loaded : instrumentation.getAllLoadedClasses()) {
                if (targets.contains(loaded.getName().replace('.', '/'))) {
                    throw new IOException("Hook target already loaded during bootstrap: " + loaded.getName());
                }
            }
            // Validate every hook before main starts; the JVM can ignore transformer exceptions.
            boolean hasMinecraft = ClassLoader.getSystemResource("net/minecraft/client/main/Main.class") != null;
            for (String target : targets) {
                if (!hasMinecraft && adapter.targets().contains(target) && !target.equals(adapter.clientClass)
                        && !hooks.targets(target)) { continue; }
                try (var input = ClassLoader.getSystemResourceAsStream(target + ".class")) {
                    if (input == null) { throw new IOException("Missing hook target " + target + " for Minecraft " + version); }
                    transform(adapter, hooks, target, input.readAllBytes());
                } catch (RuntimeException exception) { throw new IOException("Hook validation failed for " + target, exception); }
            }
            CompatibilityReport.write(agility.resolve("compatibility.json"), mods, hooks);
            LoaderRuntime runtime = new LoaderRuntime(mods, layer, sampleEvery, agility.resolve("profile.json"));
            ClientHooks.install(runtime);
            instrumentation.addTransformer(new ClassFileTransformer() {
                @Override public byte[] transform(ClassLoader loader, String name, Class<?> redefined,
                                                   ProtectionDomain domain, byte[] bytes) {
                    if (name == null || !targets.contains(name) || loader != ClassLoader.getSystemClassLoader()) { return null; }
                    try {
                        byte[] transformed = AgilityAgent.transform(adapter, hooks, name, bytes);
                        System.out.println("[Agility] Installed Minecraft hooks: " + name);
                        return transformed;
                    } catch (RuntimeException exception) {
                        System.err.println("[Agility] Fatal hook failure in " + name + ": " + exception.getMessage());
                        return new byte[0];
                    }
                }
            });
            Runtime.getRuntime().addShutdownHook(new Thread(runtime::shutdown, "agility-profile-writer"));
            System.out.println("[Agility] Ready: " + mods.size() + " isolated mod(s), Minecraft " + version
                    + ", " + hooks.size() + " developer hook(s), callback timing "
                    + (sampleEvery == 0 ? "disabled" : "1/" + sampleEvery));
        } catch (IOException | RuntimeException | Error exception) {
            try { layer.close(); } catch (IOException failure) { exception.addSuppressed(failure); }
            throw exception;
        } finally { instrumentation.removeTransformer(bootstrapGuard); }
    }

    static byte[] transform(MinecraftAdapter adapter, HookRegistry hooks, String target, byte[] bytes) {
        // Select instructions before built-ins add calls/constants; keep whole-method hook placement stable.
        byte[] current = hooks.targets(target) ? hooks.transformInstructions(bytes) : bytes;
        if (adapter.targets().contains(target)) { current = adapter.transform(current); }
        return hooks.targets(target) ? hooks.transformMethods(current) : current;
    }
}
