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

/** Optional JVM verification of the real transformed client; does not initialize Minecraft or open a window. */
public final class RealClientLinkCheck {
    private RealClientLinkCheck() {}

    public static void main(String[] arguments) throws Exception {
        Class<?> client = Class.forName("gfj", false, ClassLoader.getSystemClassLoader());
        if (client.getDeclaredMethods().length < 100) {
            throw new IllegalStateException("Expected the genuine Minecraft client, not the smoke fixture");
        }
        for (String name : new String[]{"gfi", "giq", "gsd", "wu", "hoh", "hwo", "dev.agility.bridge.GameClient", "dev.agility.bridge.GameCanvas",
                "dev.agility.bridge.GameScreen", "dev.agility.bridge.GameHooks"}) {
            Class<?> type = Class.forName(name, false, ClassLoader.getSystemClassLoader());
            System.out.println("JVM verified and linked " + name + " (" + type.getDeclaredMethods().length + " methods)");
        }
        checkBridgeReferences();
        System.out.println("JVM verified all Minecraft hooks and Agility's UI bridge without initializing the game");
    }

    private static void checkBridgeReferences() throws Exception {
        Set<String> checked = new HashSet<>();
        Path agent = Path.of(AgilityAgent.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        try (JarFile jar = new JarFile(agent.toFile())) {
            for (var entry : jar.stream().filter(item -> item.getName().startsWith("dev/agility/bridge/") && item.getName().endsWith(".class")).toList()) {
                try (var input = jar.getInputStream(entry)) {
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
