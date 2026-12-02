package dev.agility.loader;

import dev.agility.api.transform.*;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class InstructionTest {
    private static final String FIXTURE = "transformfixture.Instructions";
    private static MethodTarget method(String name, String descriptor) { return new MethodTarget(FIXTURE, name, descriptor); }
    private static MethodTarget max() { return new MethodTarget("java.lang.Math", "max", "(II)I"); }
    private static byte[] original() throws Exception {
        try (var input = InstructionTest.class.getClassLoader().getResourceAsStream("transformfixture/Instructions.class")) {
            assertNotNull(input); return input.readAllBytes();
        }
    }
    private static Class<?> transformed(HookRegistry hooks) throws Exception {
        byte[] bytes = hooks.transform(original()); hooks.freeze();
        return new ClassLoader(InstructionTest.class.getClassLoader()) {
            Class<?> define() { return defineClass(FIXTURE, bytes, 0, bytes.length); }
        }.define();
    }
    @Test void invokeOrdinalsAndShiftsPreserveOperandStackAndPriority() throws Exception {
        HookRegistry hooks = new HookRegistry(); List<String> order = new ArrayList<>();
        var target = method("calls", "(I)I"); var at = InjectionSite.invoke(max());
        hooks.registerSite("low", target, at.ordinal(1), new HookOrder(0), () -> order.add("low"));
        hooks.registerSite("high", target, at.ordinal(1), new HookOrder(2000), () -> order.add("high"));
        hooks.registerSite("after", target, at.after(), HookOrder.DEFAULT, () -> order.add("after"));
        Class<?> type = transformed(hooks);
        assertEquals(9, type.getMethod("calls", int.class).invoke(null, 9));
        assertEquals(List.of("after", "high", "low", "after"), order);
    }
    @Test void tailIsFinalBytecodeReturnAndReturnOrdinalSelectsOneExit() throws Exception {
        HookRegistry hooks = new HookRegistry(); AtomicInteger tail = new AtomicInteger(), early = new AtomicInteger();
        var target = method("exits", "(I)I");
        hooks.registerSite("tail", target, InjectionSite.tail(), HookOrder.DEFAULT, tail::incrementAndGet);
        hooks.registerSite("first-return", target, InjectionSite.returns().ordinal(0), HookOrder.DEFAULT, early::incrementAndGet);
        Class<?> type = transformed(hooks);
        assertEquals(-1, type.getMethod("exits", int.class).invoke(null, -2)); assertEquals(0, tail.get());
        assertEquals(8, type.getMethod("exits", int.class).invoke(null, 3));
        assertEquals(1, tail.get()); assertEquals(1, early.get());
    }
    @Test void constantSelectorsCoverOpcodeAndLdcConstantsWithoutMatchingInjectedOnes() throws Exception {
        HookRegistry hooks = new HookRegistry(); List<String> seen = new ArrayList<>();
        var target = method("constants", "(I)Ljava/lang/String;");
        for (Object value : List.of(5, 12345678900L, 4.25)) {
            hooks.registerSite("constant-" + value, target, InjectionSite.constant(value).after(), HookOrder.DEFAULT, () -> seen.add(value.toString()));
        }
        Class<?> type = transformed(hooks);
        assertTrue(((String) type.getMethod("constants", int.class).invoke(null, 2)).startsWith("literal7"));
        assertEquals(List.of("12345678900", "4.25", "5"), seen);
    }
    @Test void capturesInitializedPrimitiveWideAndReferenceSlotsWithLiveStack() throws Exception {
        HookRegistry hooks = new HookRegistry(); List<Object> seen = new ArrayList<>();
        var target = method("localValues", "(ILjava/lang/String;)I");
        hooks.registerCapture("locals", target, InjectionSite.invoke(method("consume", "(IJDLjava/lang/String;)I")),
                List.of(new LocalCapture(2,"I"), new LocalCapture(3,"J"), new LocalCapture(5,"D"), new LocalCapture(7,"Ljava/lang/String;")),
                HookOrder.DEFAULT, context -> {
                    assertNull(context.receiver()); assertEquals(4, context.localCount());
                    seen.add(context.local(2, Integer.class)); seen.add(context.local(3, Long.class));
                    seen.add(context.local(5, Double.class)); seen.add(context.local(7, String.class));
                    assertThrows(IllegalArgumentException.class, () -> context.local(99));
                });
        Class<?> type = transformed(hooks);
        assertEquals(25, type.getMethod("localValues", int.class, String.class).invoke(null, 3, " abc "));
        assertEquals(List.of(6,13L,3.25,"abc"), seen);
    }
    @Test void captureCanWriteBackTypeCheckedPrimitiveAndReferenceLocals() throws Exception {
        HookRegistry hooks = new HookRegistry(); List<Object> seen = new ArrayList<>();
        hooks.registerCapture("rewrite-locals", method("localWriteback", "(ILjava/lang/String;)I"),
                InjectionSite.invoke(method("noop", "()V")),
                List.of(new LocalCapture(2, "I"), new LocalCapture(3, "Ljava/lang/String;")), HookOrder.DEFAULT, context -> {
                    seen.add(context.local(2)); seen.add(context.local(3));
                    context.setLocal(2, 12);
                    context.setLocal(3, "x");
                });
        Class<?> type = transformed(hooks);
        assertEquals(13, type.getMethod("localWriteback", int.class, String.class).invoke(null, 3, " abc "), seen.toString());
        assertEquals(List.of(6, "abc"), seen);
    }
    @Test void localWritebackRejectsUnknownSlotsAndWrongTypes() {
        InstructionContext context = new InstructionContext(null, new int[]{2, 3}, new Object[]{6, "abc"},
                new Class<?>[]{int.class, String.class});
        assertThrows(IllegalArgumentException.class, () -> context.setLocal(99, 1));
        assertThrows(IllegalArgumentException.class, () -> context.setLocal(2, "wrong type"));
        assertThrows(IllegalArgumentException.class, () -> context.setLocal(2, null));
        assertEquals(6, context.local(2));
        assertEquals("abc", context.local(3));
    }
    @Test void failedCaptureDiscardsPartialLocalWrites() throws Exception {
        HookRegistry hooks = new HookRegistry();
        hooks.registerCapture("failed-local-write", method("localWriteback", "(ILjava/lang/String;)I"),
                InjectionSite.invoke(method("noop", "()V")), List.of(new LocalCapture(2, "I")), HookOrder.DEFAULT,
                context -> { context.setLocal(2, 99); throw new IllegalStateException("expected capture failure"); });
        Class<?> type = transformed(hooks);
        assertEquals(9, type.getMethod("localWriteback", int.class, String.class).invoke(null, 3, "abc"));
    }
    @Test void rejectsInvalidWideHalfUninitializedMergedAndWrongTypeCaptures() throws Exception {
        for (LocalCapture local : List.of(new LocalCapture(4,"I"), new LocalCapture(3,"I"), new LocalCapture(99,"I"), new LocalCapture(7,"Ljava/lang/Number;"))) {
            HookRegistry hooks = new HookRegistry();
            hooks.registerCapture("bad", method("localValues", "(ILjava/lang/String;)I"), InjectionSite.tail(), List.of(local), HookOrder.DEFAULT, context -> {});
            assertThrows(IllegalArgumentException.class, () -> hooks.transform(original()));
        }
        HookRegistry head = new HookRegistry();
        head.registerCapture("unset", method("localValues", "(ILjava/lang/String;)I"), InjectionSite.head(), List.of(new LocalCapture(2,"I")), HookOrder.DEFAULT, context -> {});
        assertThrows(IllegalArgumentException.class, () -> head.transform(original()));
        HookRegistry merged = new HookRegistry();
        merged.registerCapture("merged", method("initialized", "(Z)Ljava/lang/Object;"), InjectionSite.tail(), List.of(new LocalCapture(1,"Ljava/lang/String;")), HookOrder.DEFAULT, context -> {});
        assertThrows(IllegalArgumentException.class, () -> merged.transform(original()));
    }
    @Test void capturesConstructedReferencesButRejectsUninitializedAllocationAliases() throws Exception {
        HookRegistry allocated = new HookRegistry(); List<String> seen = new ArrayList<>();
        allocated.registerCapture("new", method("allocated", "()Ljava/lang/String;"), InjectionSite.tail(),
                List.of(new LocalCapture(0,"Ljava/lang/String;")), HookOrder.DEFAULT, context -> seen.add(context.local(0,String.class)));
        assertEquals("a",transformed(allocated).getMethod("allocated").invoke(null)); assertEquals(List.of("a"),seen);
        org.objectweb.asm.ClassWriter writer=new org.objectweb.asm.ClassWriter(org.objectweb.asm.ClassWriter.COMPUTE_MAXS);
        writer.visit(org.objectweb.asm.Opcodes.V21,org.objectweb.asm.Opcodes.ACC_PUBLIC,"transformfixture/Instructions",null,"java/lang/Object",null);
        var output=writer.visitMethod(org.objectweb.asm.Opcodes.ACC_PUBLIC|org.objectweb.asm.Opcodes.ACC_STATIC,"uninitialized","()V",null,null);
        output.visitCode(); output.visitTypeInsn(org.objectweb.asm.Opcodes.NEW,"java/lang/Object");
        output.visitInsn(org.objectweb.asm.Opcodes.DUP); output.visitVarInsn(org.objectweb.asm.Opcodes.ASTORE,0);
        output.visitInsn(org.objectweb.asm.Opcodes.ICONST_0); output.visitInsn(org.objectweb.asm.Opcodes.POP);
        output.visitMethodInsn(org.objectweb.asm.Opcodes.INVOKESPECIAL,"java/lang/Object","<init>","()V",false);
        output.visitInsn(org.objectweb.asm.Opcodes.RETURN); output.visitMaxs(0,1); output.visitEnd(); writer.visitEnd();
        HookRegistry unsafe=new HookRegistry();
        unsafe.registerCapture("unsafe",method("uninitialized","()V"),InjectionSite.constant(0),List.of(new LocalCapture(0,"Ljava/lang/Object;")),
                HookOrder.DEFAULT,context->{});
        assertThrows(IllegalArgumentException.class,()->unsafe.transform(writer.toByteArray()));
    }
    @Test void declaredStackMapsOverrideApparentlyAvailableDataFlowLocals() {
        org.objectweb.asm.ClassWriter writer=new org.objectweb.asm.ClassWriter(org.objectweb.asm.ClassWriter.COMPUTE_MAXS);
        writer.visit(org.objectweb.asm.Opcodes.V21,org.objectweb.asm.Opcodes.ACC_PUBLIC,"transformfixture/Instructions",null,"java/lang/Object",null);
        var output=writer.visitMethod(org.objectweb.asm.Opcodes.ACC_PUBLIC|org.objectweb.asm.Opcodes.ACC_STATIC,"cleared","(I)V",null,null);
        output.visitCode(); var label=new org.objectweb.asm.Label();
        output.visitJumpInsn(org.objectweb.asm.Opcodes.GOTO,label); output.visitLabel(label);
        output.visitFrame(org.objectweb.asm.Opcodes.F_FULL,0,new Object[]{},0,new Object[]{});
        output.visitInsn(org.objectweb.asm.Opcodes.RETURN); output.visitMaxs(0,1); output.visitEnd(); writer.visitEnd();
        HookRegistry hooks=new HookRegistry();
        hooks.registerCapture("cleared",method("cleared","(I)V"),InjectionSite.tail(),List.of(new LocalCapture(0,"I")),HookOrder.DEFAULT,context->{});
        assertThrows(IllegalArgumentException.class,()->hooks.transform(writer.toByteArray()));
    }
    @Test void redirectsCallOperandsIncludingInstanceReferenceAndWideValues() throws Exception {
        HookRegistry hooks = new HookRegistry();
        hooks.registerRedirect("max", method("calls", "(I)I"), InjectionSite.invoke(max()).ordinal(1), HookOrder.DEFAULT, call -> {
            assertNull(call.receiver()); assertEquals(2, call.argumentCount()); return call.argument(0,Integer.class) + 100;
        });
        hooks.registerRedirect("instance", method("instance", "(Ljava/lang/String;I)Ljava/lang/String;"),
                InjectionSite.invoke(new MethodTarget("java.lang.String","substring","(I)Ljava/lang/String;")), HookOrder.DEFAULT,
                call -> call.receiver(String.class) + call.argument(0,Integer.class));
        hooks.registerRedirect("wide", method("wide", "(JD)J"), InjectionSite.invoke(new MethodTarget("java.lang.Math","round","(D)J")),
                HookOrder.DEFAULT, call -> call.argument(0,Double.class).longValue() * 10);
        Class<?> type = transformed(hooks);
        assertEquals(109, type.getMethod("calls", int.class).invoke(null, 9));
        assertEquals("hello2", type.getMethod("instance", String.class,int.class).invoke(null,"hello",2));
        assertEquals(50L, type.getMethod("wide",long.class,double.class).invoke(null,3L,2.5));
    }
    @Test void redirectsStaticAndInstanceFieldReadsWritesAndVoidCalls() throws Exception {
        HookRegistry hooks = new HookRegistry(); var target = method("fields","(J)J");
        var shared = new FieldTarget(FIXTURE,"shared","J"); var amount = new FieldTarget(FIXTURE,"amount","D");
        List<Object> writes = new ArrayList<>();
        hooks.registerRedirect("static-write",target,InjectionSite.field(shared, InjectionSite.FieldOperation.WRITE),HookOrder.DEFAULT, call -> {
            assertNull(call.receiver()); writes.add(call.argument(0)); return null;
        });
        hooks.registerRedirect("instance-write",target,InjectionSite.field(amount, InjectionSite.FieldOperation.WRITE),HookOrder.DEFAULT,call -> {
            assertNotNull(call.receiver()); writes.add(call.argument(0)); return null;
        });
        hooks.registerRedirect("static-read",target,InjectionSite.field(shared, InjectionSite.FieldOperation.READ),HookOrder.DEFAULT,call -> 30L);
        hooks.registerRedirect("instance-read",target,InjectionSite.field(amount, InjectionSite.FieldOperation.READ),HookOrder.DEFAULT,call -> 7.5);
        hooks.registerRedirect("void",method("voidCall","(I)I"),InjectionSite.invoke(method("effect","(I)V")),HookOrder.DEFAULT, call -> null);
        Class<?> type = transformed(hooks); Object instance = type.getConstructor().newInstance();
        assertEquals(37L,type.getMethod("fields",long.class).invoke(instance,5L)); assertEquals(List.of(5L,5.5),writes);
        assertEquals(4L,type.getField("shared").get(null)); assertEquals(2.5,type.getField("amount").get(instance));
        assertEquals(0,type.getMethod("voidCall",int.class).invoke(null,9));
    }
    @Test void failedRedirectFallsBackOnceAndPreservesOriginalExceptions() throws Exception {
        HookRegistry hooks = new HookRegistry(); AtomicInteger attempts = new AtomicInteger();
        hooks.registerRedirect("invalid",method("fails","(I)I"),InjectionSite.invoke(new MethodTarget("java.lang.Math","floorDiv","(II)I")),
                HookOrder.DEFAULT,call -> { attempts.incrementAndGet(); return "wrong"; });
        Class<?> type = transformed(hooks);
        assertEquals(4,type.getMethod("fails",int.class).invoke(null,2));
        assertEquals(2,type.getMethod("fails",int.class).invoke(null,4)); assertEquals(1,attempts.get());
        var failure=assertThrows(InvocationTargetException.class,()->type.getMethod("fails",int.class).invoke(null,0));
        assertInstanceOf(ArithmeticException.class,failure.getCause());
    }
    @Test void interfaceRedirectPreservesReceiverAndFallbackVerification() throws Exception {
        HookRegistry hooks = new HookRegistry();
        hooks.registerRedirect("interface",method("interfaceCall","(Ljava/util/List;)I"),
                InjectionSite.invoke(new MethodTarget("java.util.List","size","()I")),HookOrder.DEFAULT,
                call -> call.receiver(java.util.List.class).size() + 10);
        assertEquals(12,transformed(hooks).getMethod("interfaceCall",java.util.List.class).invoke(null,List.of(1,2)));
    }
    @Test void protectedCrossPackageFallbackRetainsOriginalReceiverAccess() throws Exception {
        byte[] source;
        try(var input=getClass().getClassLoader().getResourceAsStream("transformfixture/ProtectedChild.class")) { source=input.readAllBytes(); }
        var node=new org.objectweb.asm.tree.ClassNode(); new org.objectweb.asm.ClassReader(source).accept(node,0);
        for(var method:node.methods) {
            for(var instruction:method.instructions) {
                if(instruction instanceof org.objectweb.asm.tree.FieldInsnNode field && field.name.equals("value")) { field.owner="transformfixture/base/ProtectedBase"; }
                if(instruction instanceof org.objectweb.asm.tree.MethodInsnNode call && call.name.equals("compute")) { call.owner="transformfixture/base/ProtectedBase"; }
            }
        }
        var writer=new org.objectweb.asm.ClassWriter(0); node.accept(writer);
        HookRegistry hooks=new HookRegistry(); String child="transformfixture.ProtectedChild", base="transformfixture.base.ProtectedBase";
        hooks.registerRedirect("protected-field",new MethodTarget(child,"read","(Ltransformfixture/ProtectedChild;)I"),
                InjectionSite.field(new FieldTarget(base,"value","I"),InjectionSite.FieldOperation.READ),HookOrder.DEFAULT,call->"invalid");
        hooks.registerRedirect("protected-call",new MethodTarget(child,"call","(Ltransformfixture/ProtectedChild;I)I"),
                InjectionSite.invoke(new MethodTarget(base,"compute","(I)I")),HookOrder.DEFAULT,call->"invalid");
        byte[] bytes=hooks.transform(writer.toByteArray()); hooks.freeze();
        Class<?> type=new ClassLoader(getClass().getClassLoader()) {
            Class<?> define() { return defineClass(child,bytes,0,bytes.length); }
        }.define();
        Object instance=type.getConstructor().newInstance();
        assertEquals(5,type.getMethod("read",type).invoke(null,instance));
        assertEquals(8,type.getMethod("call",type,int.class).invoke(null,instance,3));
    }
    @Test void entryObserverDoesNotRepeatWhenOriginalFirstInstructionIsALoopTarget() throws Exception {
        var writer=new org.objectweb.asm.ClassWriter(org.objectweb.asm.ClassWriter.COMPUTE_MAXS);
        writer.visit(org.objectweb.asm.Opcodes.V21,org.objectweb.asm.Opcodes.ACC_PUBLIC,"transformfixture/Instructions",null,"java/lang/Object",null);
        var output=writer.visitMethod(org.objectweb.asm.Opcodes.ACC_PUBLIC|org.objectweb.asm.Opcodes.ACC_STATIC,"loop","(I)I",null,null);
        output.visitCode(); var loop=new org.objectweb.asm.Label(); output.visitLabel(loop);
        output.visitFrame(org.objectweb.asm.Opcodes.F_SAME,0,null,0,null);
        output.visitIincInsn(0,-1); output.visitVarInsn(org.objectweb.asm.Opcodes.ILOAD,0);
        output.visitJumpInsn(org.objectweb.asm.Opcodes.IFGT,loop); output.visitVarInsn(org.objectweb.asm.Opcodes.ILOAD,0);
        output.visitInsn(org.objectweb.asm.Opcodes.IRETURN); output.visitMaxs(0,1); output.visitEnd(); writer.visitEnd();
        HookRegistry hooks=new HookRegistry(); AtomicInteger entries=new AtomicInteger();
        hooks.registerSite("entry",method("loop","(I)I"),InjectionSite.head(),HookOrder.DEFAULT,entries::incrementAndGet);
        byte[] bytes=hooks.transform(writer.toByteArray()); hooks.freeze();
        Class<?> type=new ClassLoader(getClass().getClassLoader()) {
            Class<?> define() { return defineClass(FIXTURE,bytes,0,bytes.length); }
        }.define();
        assertEquals(0,type.getMethod("loop",int.class).invoke(null,4)); assertEquals(1,entries.get());
    }
    @Test void overlappingRedirectsAndMissingOrdinalsFailWithHookNames() throws Exception {
        HookRegistry hooks = new HookRegistry(); var target=method("calls","(I)I");
        hooks.registerRedirect("first",target,InjectionSite.invoke(max()),HookOrder.DEFAULT,call -> 1);
        hooks.registerRedirect("second",target,InjectionSite.invoke(max()).ordinal(1),new HookOrder(2000),call -> 2);
        var failure=assertThrows(IllegalArgumentException.class,()->hooks.transform(original()));
        assertTrue(failure.getMessage().contains("first")); assertTrue(failure.getMessage().contains("second"));
        HookRegistry missing=new HookRegistry();
        missing.registerSite("missing",target,InjectionSite.invoke(max()).ordinal(2),HookOrder.DEFAULT,()->{});
        assertThrows(IllegalArgumentException.class,()->missing.transform(original()));
    }
}
