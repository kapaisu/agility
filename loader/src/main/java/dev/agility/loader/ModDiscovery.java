package dev.agility.loader;

import dev.agility.api.Environment;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class ModDiscovery {
    private ModDiscovery() {}

    static List<ModDescriptor> discover(Path directory) throws IOException {
        return discover(directory, AdapterRegistry.DEFAULT_VERSION);
    }

    static List<ModDescriptor> discover(Path directory, String minecraft) throws IOException {
        return discover(directory, minecraft, Environment.CLIENT);
    }

    static List<ModDescriptor> discover(Path directory, String minecraft, Environment side) throws IOException {
        Files.createDirectories(directory);
        List<ModDescriptor> mods = new ArrayList<>();
        try (var files = Files.list(directory)) {
            for (Path file : files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".jar"))
                    .sorted().toList()) {
                ModDescriptor mod = ModDescriptor.read(file, minecraft);
                if (mod.runsOn(side)) { mods.add(mod); }
                else { System.out.println("[Agility] Skipping " + mod.environment() + " mod " + mod.id() + " on the " + side.name().toLowerCase(java.util.Locale.ROOT)); }
            }
        }
        return resolve(mods);
    }

    static List<ModDescriptor> resolve(List<ModDescriptor> mods) throws IOException {
        Map<String, ModDescriptor> byId = new LinkedHashMap<>();
        for (ModDescriptor mod : mods) {
            if (byId.putIfAbsent(mod.id(), mod) != null) {
                throw new IOException("Duplicate mod id: " + mod.id() + " in " + byId.get(mod.id()).jar()
                        + " and " + mod.jar() + "; install one version per mod");
            }
        }
        for (ModDescriptor mod : mods) {
            for (Dependency dependency : mod.required()) { checkVersion(mod, dependency, byId, true); }
            for (Dependency dependency : mod.optional()) { checkVersion(mod, dependency, byId, false); }
            for (Dependency conflict : mod.conflicts()) {
                ModDescriptor installed = byId.get(conflict.id());
                if (installed != null && conflict.range().matches(installed.version())) {
                    throw new IOException(mod.id() + " conflicts with " + installed.id() + " "
                            + installed.version() + " (" + conflict.constraint() + ")");
                }
            }
        }
        List<ModDescriptor> sorted = new ArrayList<>();
        Set<String> visiting = new LinkedHashSet<>();
        Set<String> visited = new HashSet<>();
        for (ModDescriptor mod : mods) { visit(mod, byId, visiting, visited, sorted); }
        return List.copyOf(sorted);
    }

    private static void visit(ModDescriptor mod, Map<String, ModDescriptor> byId,
                              Set<String> visiting, Set<String> visited,
                              List<ModDescriptor> sorted) throws IOException {
        if (visited.contains(mod.id())) { return; }
        if (!visiting.add(mod.id())) {
            throw new IOException("Dependency cycle: " + String.join(" -> ", visiting) + " -> " + mod.id());
        }
        for (String id : dependencies(mod, byId)) {
            ModDescriptor dependency = byId.get(id);
            if (dependency == null) {
                throw new IOException(mod.id() + " requires missing mod " + id);
            }
            visit(dependency, byId, visiting, visited, sorted);
        }
        visiting.remove(mod.id());
        visited.add(mod.id());
        sorted.add(mod);
    }

    static List<String> dependencies(ModDescriptor mod, Map<String, ?> installed) {
        List<String> ids = new ArrayList<>(mod.depends());
        for (Dependency dependency : mod.optional()) {
            if (installed.containsKey(dependency.id())) { ids.add(dependency.id()); }
        }
        return List.copyOf(ids);
    }

    private static void checkVersion(ModDescriptor mod, Dependency dependency,
                                     Map<String, ModDescriptor> installed, boolean required) throws IOException {
        ModDescriptor target = installed.get(dependency.id());
        if (target == null) {
            if (required) { throw new IOException(mod.id() + " requires missing mod " + dependency); }
        } else if (!dependency.range().matches(target.version())) {
            throw new IOException(mod.id() + " requires " + dependency + ", installed " + target.version());
        }
    }
}
