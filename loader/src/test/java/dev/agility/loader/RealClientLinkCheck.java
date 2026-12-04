package dev.agility.loader;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.jar.JarFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

public final class RealClientLinkCheck {
    private RealClientLinkCheck() {}

    public static void main(String[] arguments) throws Exception {
        String version = AgilityAgent.minecraftVersion();
        GameAdapter adapter = AdapterRegistry.select(version, dev.agility.api.Environment.CLIENT, "official");
        linkTargets(adapter, "dev.agility.bridge.GameClient", "dev.agility.bridge.GameCanvas", "dev.agility.bridge.GameScreen", "dev.agility.bridge.GameHooks");
        checkBridgeReferences(version, "dev/agility/bridge/", "dev/agility/bridge/server/");
        System.out.println("JVM verified all Minecraft " + version + " client hooks and Agility's UI bridge without initializing the game");
    }

    static void linkTargets(GameAdapter adapter, String... bridges) throws Exception {
        ClassLoader system = ClassLoader.getSystemClassLoader();
        if (Class.forName(adapter.entryClass().replace('/', '.'), false, system).getDeclaredMethods().length < 100) {
            throw new IllegalStateException("Expected the genuine Minecraft game, not the smoke fixture");
        }
        java.util.List<String> names = new java.util.ArrayList<>(adapter.targets().stream().map(name -> name.replace('/', '.')).toList());
        names.addAll(java.util.List.of(bridges));
        for (String name : names) {
            Class<?> type = Class.forName(name, false, system);
            System.out.println("JVM verified and linked " + name + " (" + type.getDeclaredMethods().length + " methods)");
        }
    }

    static void checkBridgeReferences(String version, String prefix, String excluded) throws Exception {
        Set<String> checked = new HashSet<>();
        Path agent = Path.of(AgilityAgent.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        java.util.Map<String, byte[]> classes = new java.util.TreeMap<>();
        try (JarFile jar = new JarFile(agent.toFile())) {
            var nested = jar.getJarEntry(Bridges.RESOURCE + version + ".jar");
            if (nested == null) { throw new IllegalStateException("The loader has no bridge for Minecraft " + version); }
            try (var bridge = new java.util.jar.JarInputStream(jar.getInputStream(nested))) {
                for (var entry = bridge.getNextJarEntry(); entry != null; entry = bridge.getNextJarEntry()) {
                    String name = entry.getName();
                    if (name.startsWith(prefix) && (excluded == null || !name.startsWith(excluded)) && name.endsWith(".class")) {
                        classes.put(name, bridge.readAllBytes());
                    }
                }
            }
        }
        if (classes.isEmpty()) { throw new IllegalStateException("No bridge classes under " + prefix + " for Minecraft " + version); }
        for (byte[] bytes : classes.values()) {
            try (var input = new java.io.ByteArrayInputStream(bytes)) {
                new ClassReader(input).accept(new ClassVisitor(Opcodes.ASM9) {
                    @Override public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                        return new MethodVisitor(Opcodes.ASM9) {
                            @Override public void visitMethodInsn(int opcode, String owner, String name, String desc, boolean isInterface) {
                                String key = owner + "." + name + desc;
                                if (!checked.add(key)) { return; }
                                try {
                                    Class<?> type = Class.forName(owner.replace('/', '.'), false, ClassLoader.getSystemClassLoader());
                                    if (name.equals("<init>")) {
                                        for (Constructor<?> constructor : type.getDeclaredConstructors()) {
                                            if (Type.getConstructorDescriptor(constructor).equals(desc)) { return; }
                                        }
                                    } else if (hasMethod(type, name, desc, new HashSet<>())) { return; }
                                } catch (ClassNotFoundException exception) { throw new IllegalStateException(key, exception); }
                                throw new IllegalStateException("Unresolved bridge method: " + key);
                            }

                            @Override public void visitFieldInsn(int opcode, String owner, String name, String desc) {
                                String key = owner + "." + name + ":" + desc;
                                if (!checked.add(key)) { return; }
                                try {
                                    Class<?> type = Class.forName(owner.replace('/', '.'), false, ClassLoader.getSystemClassLoader());
                                    if (hasField(type, name, desc)) { return; }
                                } catch (ClassNotFoundException exception) { throw new IllegalStateException(key, exception); }
                                throw new IllegalStateException("Unresolved bridge field: " + key);
                            }
                        };
                    }
                }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            }
        }
        System.out.println("Resolved " + checked.size() + " bridge field/method references against actual runtime classes");
    }

    private static boolean hasMethod(Class<?> type, String name, String desc, Set<Class<?>> visited) {
        if (type == null || !visited.add(type)) { return false; }
        for (Method method : type.getDeclaredMethods()) {
            if (method.getName().equals(name) && Type.getMethodDescriptor(method).equals(desc)) { return true; }
        }
        for (Class<?> parent : type.getInterfaces()) {
            if (hasMethod(parent, name, desc, visited)) { return true; }
        }
        return hasMethod(type.getSuperclass(), name, desc, visited);
    }

    private static boolean hasField(Class<?> type, String name, String desc) {
        if (type == null) { return false; }
        for (var field : type.getDeclaredFields()) {
            if (field.getName().equals(name) && Type.getDescriptor(field.getType()).equals(desc)) { return true; }
        }
        return hasField(type.getSuperclass(), name, desc);
    }
}
