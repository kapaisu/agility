package dev.agility.loader;

import dev.agility.api.transform.HookPoint;
import dev.agility.api.transform.HookOrder;
import dev.agility.api.transform.MethodTarget;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.Opcodes;
import static org.junit.jupiter.api.Assertions.*;

class HookRegistryTest {
    @Test void prioritiesAreDescendingStableAndDoNotOverflow() throws Exception {
        HookRegistry hooks = new HookRegistry();
        List<String> calls = new ArrayList<>();
        var target = new MethodTarget("hookfixture.Target", "integer", "(Z)I");
        hooks.register("low", target, HookPoint.HEAD, new HookOrder(Integer.MIN_VALUE), () -> calls.add("low"));
        hooks.register("first-tie", target, HookPoint.HEAD, HookOrder.DEFAULT, () -> calls.add("first"));
        hooks.register("high", target, HookPoint.HEAD, new HookOrder(Integer.MAX_VALUE), () -> calls.add("high"));
        hooks.register("second-tie", target, HookPoint.HEAD, HookOrder.DEFAULT, () -> calls.add("second"));
        byte[] transformed = hooks.transform(fixture()); hooks.freeze();
        assertEquals(42, define(transformed).getMethod("integer", boolean.class).invoke(null, true));
        assertEquals(List.of("high", "first", "second", "low"), calls);
        assertTrue(hooks.diagnostics().contains("\"priority\":2147483647"));
    }
    private static byte[] fixture() {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, "hookfixture/Target", null, "java/lang/Object", null);
        var integer = writer.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "integer", "(Z)I", null, null);
        integer.visitCode(); integer.visitVarInsn(Opcodes.ILOAD, 0);
        Label other = new Label(); integer.visitJumpInsn(Opcodes.IFEQ, other);
        integer.visitLdcInsn(42); integer.visitInsn(Opcodes.IRETURN);
        integer.visitLabel(other); integer.visitLdcInsn(7); integer.visitInsn(Opcodes.IRETURN);
        integer.visitMaxs(0, 0); integer.visitEnd();
        var wide = writer.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "wide", "()J", null, null);
        wide.visitCode(); wide.visitLdcInsn(1234567890123L); wide.visitInsn(Opcodes.LRETURN);
        wide.visitMaxs(0, 0); wide.visitEnd();
        var fail = writer.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "fail", "()V", null, null);
        fail.visitCode(); fail.visitInsn(Opcodes.ACONST_NULL); fail.visitInsn(Opcodes.ATHROW);
        fail.visitMaxs(0, 0); fail.visitEnd();
        writer.visitEnd(); return writer.toByteArray();
    }

    private static Class<?> define(byte[] bytes) {
        return new ClassLoader(HookRegistryTest.class.getClassLoader()) {
            Class<?> define() { return defineClass("hookfixture.Target", bytes, 0, bytes.length); }
        }.define();
    }

    @Test void orderedHeadAndReturnHooksPreserveBranchingAndWideReturnValues() throws Exception {
        HookRegistry hooks = new HookRegistry();
        List<String> calls = new ArrayList<>();
        var target = new MethodTarget("hookfixture.Target", "integer", "(Z)I");
        hooks.register("aa/head", target, HookPoint.HEAD, () -> calls.add("head"));
        hooks.register("bb/head", target, HookPoint.HEAD, () -> calls.add("second"));
        hooks.register("aa/return", target, HookPoint.RETURN, () -> calls.add("return"));
        hooks.register("aa/wide", new MethodTarget("hookfixture.Target", "wide", "()J"), HookPoint.RETURN, () -> calls.add("wide"));
        hooks.freeze();
        Class<?> type = define(hooks.transform(fixture()));
        assertEquals(42, type.getMethod("integer", boolean.class).invoke(null, true));
        assertEquals(7, type.getMethod("integer", boolean.class).invoke(null, false));
        assertEquals(1234567890123L, type.getMethod("wide").invoke(null));
        assertEquals(List.of("head", "second", "return", "head", "second", "return", "wide"), calls);
        assertThrows(IllegalStateException.class, () -> hooks.register("late", target, HookPoint.HEAD, () -> {}));
    }

    @Test void failingCallbacksDisableThemselvesWithoutBreakingOtherHooks() throws Exception {
        HookRegistry hooks = new HookRegistry();
        int[] failed = {0}, healthy = {0};
        var target = new MethodTarget("hookfixture.Target", "integer", "(Z)I");
        hooks.register("bad", target, HookPoint.HEAD, () -> { failed[0]++; throw new IllegalStateException("expected hook failure"); });
        hooks.register("good", target, HookPoint.RETURN, () -> healthy[0]++);
        hooks.freeze();
        Class<?> type = define(hooks.transform(fixture()));
        type.getMethod("integer", boolean.class).invoke(null, true);
        type.getMethod("integer", boolean.class).invoke(null, false);
        assertEquals(1, failed[0]); assertEquals(2, healthy[0]);
    }

    @Test void exactTargetsDescriptorsAndReservedNamespacesAreChecked() {
        HookRegistry hooks = new HookRegistry();
        assertThrows(IllegalArgumentException.class, () -> hooks.register("bad",
                new MethodTarget("java.lang.String", "length", "()I"), HookPoint.HEAD, () -> {}));
        for (String descriptor : List.of("(V)V", "(I)Vgarbage", "(Ljava/lang/String)V", "([V)V")) {
            assertThrows(IllegalArgumentException.class, () -> hooks.register("bad",
                    new MethodTarget("hookfixture.Target", "integer", descriptor), HookPoint.HEAD, () -> {}));
        }
        hooks.register("missing", new MethodTarget("hookfixture.Target", "integer", "()V"), HookPoint.HEAD, () -> {});
        String failure = assertThrows(IllegalArgumentException.class, () -> hooks.transform(fixture())).getMessage();
        assertTrue(failure.contains("missing") && failure.contains("integer"));
    }
}
