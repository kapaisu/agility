package dev.agility.loader;

import java.nio.file.Path;
import java.nio.file.Files;

public final class Diagnostics {
    private Diagnostics() {}

    public static void main(String[] arguments) {
        if (arguments.length > 0 && arguments[0].equals("server")) {
            ServerLauncher.main(java.util.Arrays.copyOfRange(arguments, 1, arguments.length));
            return;
        }
        try { inspect(arguments); }
        catch (Exception exception) {
            System.err.println("Agility validation failed: " + exception.getMessage());
            for (Throwable cause = exception.getCause(); cause != null; cause = cause.getCause()) {
                System.err.println("  " + cause.getMessage());
            }
            System.exit(1);
        }
    }

    private static void inspect(String[] arguments) throws Exception {
        String version = Diagnostics.class.getPackage().getImplementationVersion();
        if (version == null) { version = "development"; }
        if (arguments.length == 1 && (arguments[0].equals("--version") || arguments[0].equals("version"))) {
            System.out.println(version);
            return;
        }
        if (arguments.length == 1 && arguments[0].equals("capabilities")) {
            try (var input = Diagnostics.class.getResourceAsStream("/dev/agility/capabilities.json")) {
                if (input == null) { throw new java.io.IOException("Missing capability manifest"); }
                System.out.print(new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
            }
            return;
        }
        if (arguments.length == 1 && arguments[0].equals("adapters")) {
            for (String minecraftVersion : AdapterRegistry.versions()) {
                MinecraftAdapter adapter = AdapterRegistry.select(minecraftVersion, "official");
                System.out.println(minecraftVersion + " client official: " + adapter.targets());
            }
            for (String minecraftVersion : AdapterRegistry.serverVersions()) {
                GameAdapter adapter = AdapterRegistry.select(minecraftVersion, dev.agility.api.Environment.SERVER, "official");
                System.out.println(minecraftVersion + " server official: " + adapter.targets());
            }
            return;
        }
        if (arguments.length == 0 || (arguments.length == 1
                && (arguments[0].equals("--help") || arguments[0].equals("-h") || arguments[0].equals("help")))) {
            System.out.println("Agility " + version + " | Minecraft adapters " + AdapterRegistry.versions());
            System.out.println("Usage: java -jar agility-loader-" + version + ".jar inspect <mods directory> [client|server]");
            System.out.println("       java -jar agility-loader-" + version + ".jar server [Minecraft server arguments]");
            System.out.println("Commands: inspect, server, adapters, capabilities, --version, --help");
            return;
        }
        if (arguments.length < 2 || arguments.length > 3 || !arguments[0].equals("inspect")
                || (arguments.length == 3 && !arguments[2].equals("client") && !arguments[2].equals("server"))) {
            throw new IllegalArgumentException("Unknown command or arguments; use --help");
        }
        dev.agility.api.Environment side = arguments.length == 3 && arguments[2].equals("server")
                ? dev.agility.api.Environment.SERVER : dev.agility.api.Environment.CLIENT;
        Path directory = Path.of(arguments[1]);
        if (!Files.isDirectory(directory)) {
            throw new IllegalArgumentException("Mod directory does not exist: " + directory);
        }
        String minecraft = System.getProperty("agility.minecraft", AdapterRegistry.DEFAULT_VERSION);
        AdapterRegistry.select(minecraft, side, System.getProperty("agility.namespace", "official"));
        var mods = ModDiscovery.discover(directory, minecraft, side);
        try (ModLayer layer = new ModLayer(mods)) {
            for (ModDescriptor mod : mods) {
                System.out.println(mod.id() + " " + mod.version() + " -> " + mod.entrypoint()
                        + (mod.required().isEmpty() ? "" : " requires " + mod.required())
                        + (mod.optional().isEmpty() ? "" : " optional " + mod.optional())
                        + (mod.bootstrap().isEmpty() ? "" : " bootstrap " + mod.bootstrap()));
                if (layer.loader(mod.id()) == null) { throw new IllegalStateException("Missing mod class loader"); }
            }
        }
    }
}
