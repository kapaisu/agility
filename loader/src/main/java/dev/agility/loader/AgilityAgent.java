package dev.agility.loader;

import dev.agility.api.Environment;
import java.io.IOException;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.ProtectionDomain;
import java.util.LinkedHashSet;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Set;

public final class AgilityAgent {
    private AgilityAgent() {}

    public static void premain(String arguments, Instrumentation instrumentation) throws IOException {
        start(instrumentation, environment());
    }

    static Environment environment() {
        String requested = System.getProperty("agility.environment", "");
        if (requested.equals("server")) { return Environment.SERVER; }
        if (requested.equals("client")) { return Environment.CLIENT; }
        if (!requested.isEmpty()) { throw new IllegalArgumentException("agility.environment must be client or server"); }
        boolean client = ClassLoader.getSystemResource("net/minecraft/client/main/Main.class") != null;
        boolean server = ClassLoader.getSystemResource("net/minecraft/server/Main.class") != null;
        return !client && server ? Environment.SERVER : Environment.CLIENT;
    }

    static String minecraftVersion() throws IOException {
        String requested = System.getProperty("agility.minecraft", "").trim();
        String detected = null;
        byte[] metadata = GameResources.read(ClassLoader.getSystemClassLoader(), "version.json");
        if (metadata != null) {
            var match = java.util.regex.Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"")
                    .matcher(new String(metadata, java.nio.charset.StandardCharsets.UTF_8));
            if (match.find()) { detected = match.group(1); }
        }
        if (!requested.isEmpty() && detected != null && !requested.equals(detected)) {
            throw new IOException("agility.minecraft is " + requested + " but the game on the class path is Minecraft " + detected);
        }
        return !requested.isEmpty() ? requested : detected != null ? detected : AdapterRegistry.DEFAULT_VERSION;
    }

    static void start(Instrumentation instrumentation, Environment environment) throws IOException {
        String version = minecraftVersion();
        GameAdapter adapter = AdapterRegistry.select(version, environment, System.getProperty("agility.namespace", "official"));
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
        Bridges.install(instrumentation, version, agility);
        List<ModDescriptor> mods = ModDiscovery.discover(agility.resolve("mods"), version, environment);
        ModLayer layer = new ModLayer(mods);
        int hookSampleEvery;
        try { hookSampleEvery = Integer.parseInt(System.getProperty("agility.hookProfileEvery", Integer.toString(sampleEvery))); }
        catch (NumberFormatException exception) {
            throw new IllegalArgumentException("agility.hookProfileEvery must be an integer >= 0", exception);
        }
        HookRegistry hooks = new HookRegistry(hookSampleEvery);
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
            String main = environment == Environment.SERVER ? "net/minecraft/server/Main.class" : "net/minecraft/client/main/Main.class";
            boolean hasMinecraft = ClassLoader.getSystemResource(main) != null;
            Map<String, byte[][]> validated = new ConcurrentHashMap<>();
            for (String target : targets) {
                if (!hasMinecraft && adapter.targets().contains(target) && !target.equals(adapter.entryClass())
                        && !hooks.targets(target)) { continue; }
                byte[] original = GameResources.read(ClassLoader.getSystemClassLoader(), target + ".class");
                if (original == null) { throw new IOException("Missing hook target " + target + " for Minecraft " + version); }
                try { validated.put(target, new byte[][]{original, transform(adapter, hooks, target, original)}); }
                catch (RuntimeException exception) { throw new IOException("Hook validation failed for " + target, exception); }
            }
            CompatibilityReport.write(agility.resolve("compatibility.json"), mods, hooks);
            LoaderRuntime runtime = new LoaderRuntime(mods, layer, sampleEvery, agility.resolve("profile.json"), environment, hooks);
            if (environment == Environment.SERVER) { ServerHooks.install(runtime); } else { ClientHooks.install(runtime); }
            instrumentation.addTransformer(new ClassFileTransformer() {
                @Override public byte[] transform(ClassLoader loader, String name, Class<?> redefined,
                                                   ProtectionDomain domain, byte[] bytes) {
                    if (name == null || !targets.contains(name) || loader != ClassLoader.getSystemClassLoader()) { return null; }
                    try {
                        byte[][] cached = validated.remove(name);
                        byte[] transformed = cached != null && Arrays.equals(cached[0], bytes) ? cached[1]
                                : AgilityAgent.transform(adapter, hooks, name, bytes);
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
                    + (environment == Environment.SERVER ? " server" : "")
                    + ", " + hooks.size() + " developer hook(s), callback timing "
                    + (sampleEvery == 0 ? "disabled" : "1/" + sampleEvery));
        } catch (IOException | RuntimeException | Error exception) {
            try { layer.close(); } catch (IOException failure) { exception.addSuppressed(failure); }
            throw exception;
        } finally { instrumentation.removeTransformer(bootstrapGuard); }
    }

    static byte[] transform(GameAdapter adapter, HookRegistry hooks, String target, byte[] bytes) {
        byte[] current = hooks.targets(target) ? hooks.transformInstructions(bytes) : bytes;
        if (adapter.targets().contains(target)) { current = adapter.transform(current); }
        return hooks.targets(target) ? hooks.transformMethods(current) : current;
    }
}
