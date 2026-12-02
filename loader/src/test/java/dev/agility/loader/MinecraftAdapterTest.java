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
        assertEquals(java.util.List.of("1.21.11"), AdapterRegistry.versions());
        var adapter = AdapterRegistry.select("1.21.11", "official");
        assertEquals("gfj", adapter.method("client.tick").className());
        assertEquals("x", adapter.method("client.tick").methodName());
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
        // JVM verification is exercised by defining and executing transformed bytecode.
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
}
