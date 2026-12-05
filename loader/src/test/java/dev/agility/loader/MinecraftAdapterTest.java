package dev.agility.loader;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import static org.junit.jupiter.api.Assertions.*;

class MinecraftAdapterTest {
    @Test void registryRejectsUnsupportedVersionsAndUnshippedBridgeNamespaces() throws Exception {
        var supported = java.util.List.of("1.21", "1.21.1", "1.21.2", "1.21.3", "1.21.4", "1.21.5", "1.21.6", "1.21.7", "1.21.8",
                "1.21.9", "1.21.10", "1.21.11", "26.1", "26.1.1", "26.1.2", "26.2", "26.3");
        assertEquals(supported, AdapterRegistry.versions());
        assertEquals(supported, AdapterRegistry.serverVersions());
        for (String version : supported) {
            AdapterRegistry.select(version, dev.agility.api.Environment.CLIENT, "official");
            AdapterRegistry.select(version, dev.agility.api.Environment.SERVER, "official");
        }
        var current = AdapterRegistry.select("26.3", dev.agility.api.Environment.CLIENT, "official");
        assertEquals("net.minecraft.client.Minecraft", current.method("client.tick").className());
        assertEquals("runTick", current.method("client.frame").methodName());
        assertEquals(java.util.List.of("net/minecraft/client/Minecraft", "net/minecraft/client/KeyboardHandler", "net/minecraft/client/gui/Hud",
                "net/minecraft/client/gui/screens/TitleScreen", "net/minecraft/client/player/AbstractClientPlayer", "net/minecraft/network/Connection", "net/minecraft/client/renderer/LevelRenderer",
                "net/minecraft/client/renderer/entity/EntityRenderDispatcher"), current.targets());
        assertEquals("tickServer", AdapterRegistry.select("26.3", dev.agility.api.Environment.SERVER, "official").method("server.tick").methodName());
        var adapter = AdapterRegistry.select("1.21.11", "official");
        assertEquals("gfj", adapter.method("client.tick").className());
        assertEquals("x", adapter.method("client.tick").methodName());
        assertEquals("fgo", AdapterRegistry.select("1.21.1", "official").method("client.tick").className());
        assertThrows(java.io.IOException.class, () -> AdapterRegistry.select("1.20.1", "official"));
        assertThrows(java.io.IOException.class, () -> AdapterRegistry.select("1.21.11", "named"));
        assertThrows(IllegalArgumentException.class, () -> adapter.method("guess"));
    }
    @Test void hooksAreInsertedOnAllNormalReturns() throws Exception {
        byte[] original;
        try (var input = getClass().getClassLoader().getResourceAsStream("gfj.class")) {
            assertNotNull(input);
            original = input.readAllBytes();
        }
        byte[] transformed = new MinecraftAdapter("official").transform(original);
        int[] ticks = new int[1];
        int[] frames = new int[1];
        new ClassReader(transformed).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override public MethodVisitor visitMethod(int access, String name, String descriptor,
                                                       String signature, String[] exceptions) {
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override public void visitMethodInsn(int opcode, String owner, String method,
                                                           String desc, boolean isInterface) {
                        if (owner.equals(MinecraftAdapter.HOOKS)) {
                            if (method.equals("afterTick")) { ticks[0]++; }
                            if (method.equals("afterFrame")) { frames[0]++; }
                        }
                    }
                };
            }
        }, 0);
        assertEquals(1, ticks[0]);
        assertEquals(2, frames[0]);
        Class<?> type = new ClassLoader(getClass().getClassLoader()) {
            Class<?> define() { return defineClass("gfj", transformed, 0, transformed.length); }
        }.define();
        Object instance = type.getDeclaredConstructor().newInstance();
        type.getMethod("x").invoke(instance);
        type.getMethod("d", boolean.class).invoke(instance, true);
        type.getMethod("d", boolean.class).invoke(instance, false);
    }

    @Test void instructionSelectorsCannotMatchAdapterInjectedCalls() throws Exception {
        byte[] original;
        try(var input=getClass().getClassLoader().getResourceAsStream("gfj.class")) { original=input.readAllBytes(); }
        HookRegistry hooks=new HookRegistry(); MinecraftAdapter adapter=new MinecraftAdapter("official");
        hooks.registerSite("original-only",adapter.method("client.frame"),
                dev.agility.api.transform.InjectionSite.invoke(new dev.agility.api.transform.MethodTarget(
                        "dev.agility.loader.ClientHooks","afterFrame","()V")),dev.agility.api.transform.HookOrder.DEFAULT,()->{});
        assertThrows(IllegalArgumentException.class,()->AgilityAgent.transform(adapter,hooks,"gfj",original));
    }

    @Test void unsupportedClassesAndMissingMethodsAreRejected() {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, "gfj", null, "java/lang/Object", null);
        writer.visitEnd();
        assertThrows(IllegalArgumentException.class,
                () -> new MinecraftAdapter("official").transform(writer.toByteArray()));
        assertThrows(IllegalArgumentException.class, () -> new MinecraftAdapter("guess"));
    }

    @Test void olderVersionsHookRawKeysAndEntityRenderWithoutTypedEvents() throws Exception {
        GameAdapter adapter = AdapterRegistry.select("1.21.1", dev.agility.api.Environment.CLIENT, "official");
        byte[] keyboard = adapter.transform(target("fgn", "a", "(JIIII)V"));
        byte[] dispatcher = adapter.transform(target("gkh", "a", "(Lbsr;DDDFFLfbi;Lgez;I)V"));
        java.util.List<String> calls = new java.util.ArrayList<>();
        for (byte[] bytes : java.util.List.of(keyboard, dispatcher)) {
            new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override public void visitInsn(int opcode) { if (opcode == Opcodes.ACONST_NULL) { calls.add("null"); } }
                        @Override public void visitMethodInsn(int opcode, String owner, String method, String desc, boolean isInterface) {
                            calls.add(owner + "." + method + desc);
                        }
                    };
                }
            }, 0);
        }
        assertEquals(java.util.List.of("java/lang/Object.<init>()V", MinecraftAdapter.HOOKS + ".key(IIII)Z", "java/lang/Object.<init>()V", "null",
                MinecraftAdapter.HOOKS + ".entityRender(Ljava/lang/Object;Ljava/lang/Object;DDDLjava/lang/Object;Ljava/lang/Object;)V"), calls);
        ClassLoader loader = new ClassLoader(getClass().getClassLoader()) {
            { defineClass("fgn", keyboard, 0, keyboard.length); defineClass("gkh", dispatcher, 0, dispatcher.length); }
        };
        Class<?> keys = loader.loadClass("fgn");
        keys.getMethod("a", long.class, int.class, int.class, int.class, int.class)
                .invoke(keys.getDeclaredConstructor().newInstance(), 0L, 65, 30, 1, 0);
        Class.forName("gkh", true, loader);
    }

    private static byte[] target(String owner, String method, String descriptor) {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, owner, null, "java/lang/Object", null);
        MethodVisitor init = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitCode();
        init.visitVarInsn(Opcodes.ALOAD, 0);
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        init.visitInsn(Opcodes.RETURN);
        init.visitMaxs(0, 0);
        MethodVisitor body = writer.visitMethod(Opcodes.ACC_PUBLIC, method, descriptor, null, null);
        body.visitCode();
        body.visitInsn(Opcodes.RETURN);
        body.visitMaxs(0, 0);
        writer.visitEnd();
        return writer.toByteArray();
    }
}
