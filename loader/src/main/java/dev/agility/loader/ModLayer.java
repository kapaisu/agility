package dev.agility.loader;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarFile;

/** Namespace isolation, not a security sandbox. Each mod sees only its own and declared dependency classes. */
final class ModLayer implements AutoCloseable {
    private final Map<String, IsolatedLoader> loaders = new LinkedHashMap<>();

    ModLayer(List<ModDescriptor> ordered) throws IOException {
        try {
            for (ModDescriptor mod : ordered) {
                List<IsolatedLoader> dependencies = new ArrayList<>();
                for (String id : ModDiscovery.dependencies(mod, loaders)) {
                    IsolatedLoader dependency = loaders.get(id);
                    if (dependency == null) { throw new IOException("Dependencies must be resolved before " + mod.id()); }
                    dependencies.add(dependency);
                }
                Set<String> classes = index(mod.jar());
                String entrypoint = mod.entrypoint();
                if (!classes.contains(entrypoint) || (!mod.bootstrap().isEmpty() && !classes.contains(mod.bootstrap()))) {
                    throw new IOException(mod.id() + ": entrypoint/bootstrap class is missing from its JAR");
                }
                IsolatedLoader loader = new IsolatedLoader(mod.id(), mod.jar(), classes, dependencies);
                loaders.put(mod.id(), loader);
            }
        } catch (IOException | RuntimeException exception) {
            try { close(); } catch (IOException failure) { exception.addSuppressed(failure); }
            throw exception;
        }
    }

    ClassLoader loader(String id) { return loaders.get(id); }

    private static Set<String> index(Path path) throws IOException {
        Set<String> classes = new HashSet<>();
        try (JarFile jar = new JarFile(path.toFile())) {
            if (jar.getManifest() != null && jar.getManifest().getMainAttributes().getValue("Class-Path") != null) {
                throw new IOException(path + ": manifest Class-Path is unsupported; declare Agility dependencies");
            }
            if (jar.getJarEntry("META-INF/INDEX.LIST") != null) {
                throw new IOException(path + ": external JAR indexes are unsupported");
            }
            for (var entry : jar.stream().filter(item -> item.getName().endsWith(".class")).toList()) {
                String resource = entry.getName();
                if (resource.startsWith("META-INF/versions/")) {
                    if (!jar.isMultiRelease()) { continue; }
                    String[] parts = resource.split("/", 4);
                    try {
                        if (parts.length != 4 || Integer.parseInt(parts[2]) < 9
                                || Integer.parseInt(parts[2]) > Runtime.version().feature()) { continue; }
                    } catch (NumberFormatException exception) { throw new IOException("Invalid multi-release class: " + resource, exception); }
                    resource = parts[3];
                }
                if (resource.equals("module-info.class")) { continue; }
                String name = resource.substring(0, resource.length() - 6).replace('/', '.');
                if (name.startsWith("java.") || name.startsWith("javax.") || name.startsWith("jdk.")
                        || name.startsWith("sun.") || name.startsWith("dev.agility.api.")
                        || name.startsWith("dev.agility.loader.") || name.startsWith("dev.agility.bridge.")
                        || name.startsWith("net.minecraft.") || ModLayer.class.getClassLoader().getResource(resource) != null) {
                    throw new IOException(path.getFileName() + " bundles a reserved/runtime class: " + name
                            + ". Compile against the API; relocate bundled libraries that collide with the runtime.");
                }
                classes.add(name);
            }
        }
        return Set.copyOf(classes);
    }

    @Override public void close() throws IOException {
        IOException failure = null;
        for (IsolatedLoader loader : loaders.values()) {
            try { loader.close(); }
            catch (IOException exception) {
                if (failure == null) { failure = exception; } else { failure.addSuppressed(exception); }
            }
        }
        if (failure != null) { throw failure; }
    }

    private static final class IsolatedLoader extends URLClassLoader {
        private final List<IsolatedLoader> dependencies;
        private final Map<String, IsolatedLoader> visible;

        IsolatedLoader(String id, Path jar, Set<String> own, List<IsolatedLoader> dependencies) throws IOException {
            // Validate before opening a loader, so construction failures cannot leak its JAR handle.
            this(id, jar, own, dependencies, visibility(id, own, dependencies));
        }

        private IsolatedLoader(String id, Path jar, Set<String> own, List<IsolatedLoader> dependencies,
                               Map<String, IsolatedLoader> visible) throws IOException {
            super("agility/" + id, new URL[]{jar.toUri().toURL()}, ModLayer.class.getClassLoader());
            this.dependencies = List.copyOf(dependencies);
            for (String name : own) { visible.put(name, this); }
            this.visible = Map.copyOf(visible);
        }

        private static Map<String, IsolatedLoader> visibility(String id, Set<String> own,
                                                              List<IsolatedLoader> dependencies) throws IOException {
            Map<String, IsolatedLoader> visible = new LinkedHashMap<>();
            for (IsolatedLoader dependency : dependencies) {
                for (var entry : dependency.visible.entrySet()) {
                    IsolatedLoader previous = visible.putIfAbsent(entry.getKey(), entry.getValue());
                    if (own.contains(entry.getKey()) || (previous != null && previous != entry.getValue())) {
                        throw new IOException("Ambiguous class " + entry.getKey() + " visible to " + id
                                + "; relocate the duplicate library or remove the conflicting dependency");
                    }
                }
            }
            return visible;
        }

        @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            synchronized (getClassLoadingLock(name)) {
                Class<?> loaded = findLoadedClass(name);
                if (loaded == null) {
                    IsolatedLoader provider = visible.get(name);
                    loaded = provider == this ? findClass(name)
                            : provider != null ? provider.loadClass(name) : getParent().loadClass(name);
                }
                if (resolve) { resolveClass(loaded); }
                return loaded;
            }
        }

        private void resources(String name, Set<URL> found) {
            URL ownResource = findResource(name);
            if (ownResource != null) { found.add(ownResource); }
            for (IsolatedLoader dependency : dependencies) { dependency.resources(name, found); }
        }

        @Override public URL getResource(String name) {
            Set<URL> found = new LinkedHashSet<>();
            resources(name, found);
            return found.isEmpty() ? getParent().getResource(name) : found.iterator().next();
        }

        @Override public Enumeration<URL> getResources(String name) throws IOException {
            Set<URL> found = new LinkedHashSet<>();
            resources(name, found);
            found.addAll(Collections.list(getParent().getResources(name)));
            return Collections.enumeration(found);
        }
    }
}
