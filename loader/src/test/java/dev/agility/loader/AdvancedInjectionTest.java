package dev.agility.loader;

import dev.agility.api.transform.MethodTarget;
import dev.agility.api.transform.HookOrder;
import java.lang.reflect.InvocationTargetException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AdvancedInjectionTest {
    @Test void priorityOrdersAllMutationsWithoutChangingDispatchIds() throws Exception {
        HookRegistry hooks = new HookRegistry();
        var target = method("integer", "(I)I");
        hooks.registerArgument("low-argument", target, 0, new HookOrder(100), value -> (int) value + 1);
        hooks.registerReturn("low-return", target, new HookOrder(100), value -> (int) value + 3);
        hooks.registerArgument("high-argument", target, 0, new HookOrder(2000), value -> (int) value * 2);
        hooks.registerReturn("high-return", target, new HookOrder(2000), value -> (int) value * 10);
        Class<?> type = transformed(hooks);
        assertEquals(143, type.getMethod("integer", int.class).invoke(null, 3));
    }

    @Test void highPriorityCancellationStopsLowerPriorityMutations() throws Exception {
        HookRegistry hooks = new HookRegistry(); int[] lower = {0};
        var target = method("integer", "(I)I");
        hooks.registerArgument("low", target, 0, new HookOrder(0), value -> { lower[0]++; return value; });
        hooks.registerInjection("high", target, new HookOrder(2000), call -> call.cancel(90));
        Class<?> type = transformed(hooks);
        assertEquals(90, type.getMethod("integer", int.class).invoke(null, 3));
        assertEquals(0, lower[0]); assertEquals(0, type.getField("bodies").get(null));
    }
    private static MethodTarget method(String name, String descriptor) {
        return new MethodTarget("transformfixture.Target", name, descriptor);
    }
    private static Class<?> transformed(HookRegistry hooks) throws Exception {
        byte[] bytes;
        try (var input = AdvancedInjectionTest.class.getClassLoader().getResourceAsStream("transformfixture/Target.class")) {
            assertNotNull(input); bytes = hooks.transform(input.readAllBytes());
        }
        hooks.freeze();
        return new ClassLoader(AdvancedInjectionTest.class.getClassLoader()) {
            Class<?> define() { return defineClass("transformfixture.Target", bytes, 0, bytes.length); }
        }.define();
    }

    @Test void cancellationSkipsBodyAndLaterHooksButNormalCallsContinue() throws Exception {
        HookRegistry hooks = new HookRegistry();
        int[] later = {0};
        var target = method("integer", "(I)I");
        hooks.registerInjection("first", target, context -> {
            assertNull(context.receiver()); assertEquals(1, context.argumentCount());
            if ((int) context.argument(0) == 3) { context.cancel(99); }
        });
        hooks.registerArgument("later", target, 0, value -> { later[0]++; return value; });
        Class<?> type = transformed(hooks);
        assertEquals(99, type.getMethod("integer", int.class).invoke(null, 3));
        assertEquals(0, type.getField("bodies").get(null)); assertEquals(0, later[0]);
        assertEquals(8, type.getMethod("integer", int.class).invoke(null, 4));
        assertEquals(1, type.getField("bodies").get(null)); assertEquals(1, later[0]);
        assertEquals(1, hooks.conflicts().size());
    }

    @Test void instanceAndVoidCancellationPreserveFramesWithWideArguments() throws Exception {
        HookRegistry hooks = new HookRegistry();
        hooks.registerInjection("wide", method("wide", "(JDJ)J"), context -> {
            assertNotNull(context.receiver()); assertEquals(3, context.argumentCount());
            assertEquals(2.5, context.argument(1));
            if ((long) context.argument(0) == 1L) { context.cancel(123L); }
        });
        hooks.registerInjection("void", method("action", "(Z)V"), context -> context.cancel());
        Class<?> type = transformed(hooks);
        Object instance = type.getConstructor().newInstance();
        assertEquals(123L, type.getMethod("wide", long.class, double.class, long.class).invoke(instance, 1L, 2.5, 3L));
        assertEquals(9L, type.getMethod("wide", long.class, double.class, long.class).invoke(instance, 4L, 2.5, 3L));
        type.getMethod("action", boolean.class).invoke(null, true);
        assertEquals(1, type.getField("bodies").get(null));
    }

    @Test void argumentAndReturnModifiersChainInOrderAndHandleReferencesAndWideTypes() throws Exception {
        HookRegistry hooks = new HookRegistry();
        hooks.registerArgument("first", method("integer", "(I)I"), 0, value -> (int) value + 1);
        hooks.registerArgument("second", method("integer", "(I)I"), 0, value -> (int) value * 2);
        hooks.registerReturn("return", method("integer", "(I)I"), value -> (int) value + 5);
        hooks.registerArgument("wide", method("wide", "(JDJ)J"), 2, value -> 40L);
        hooks.registerReturn("wide-result", method("wide", "(JDJ)J"), value -> (long) value * 2);
        hooks.registerReturn("double", method("floating", "(D)D"), value -> (double) value + 0.5);
        hooks.registerArgument("text", method("text", "(Ljava/lang/String;)Ljava/lang/String;"), 0, value -> " replaced ");
        hooks.registerReturn("text-result", method("text", "(Ljava/lang/String;)Ljava/lang/String;"), value -> value + "!");
        hooks.registerReturn("array", method("array", "([I)[I"), value -> new int[]{9});
        Class<?> type = transformed(hooks); Object instance = type.getConstructor().newInstance();
        assertEquals(21, type.getMethod("integer", int.class).invoke(null, 3));
        assertEquals(86L, type.getMethod("wide", long.class, double.class, long.class).invoke(instance, 1L, 2.5, 3L));
        assertEquals(2.5, type.getMethod("floating", double.class).invoke(null, 4.0));
        assertEquals("replaced!", type.getMethod("text", String.class).invoke(instance, "old"));
        assertArrayEquals(new int[]{9}, (int[]) type.getMethod("array", int[].class).invoke(null, new int[]{1}));
    }

    @Test void invalidReplacementsAndThrownCallbacksFallBackWithoutCorruptingTheMethod() throws Exception {
        HookRegistry hooks = new HookRegistry(); int[] calls = {0};
        hooks.registerArgument("wrong-argument", method("integer", "(I)I"), 0, value -> "wrong");
        hooks.registerInjection("wrong-cancel", method("integer", "(I)I"), context -> { calls[0]++; context.cancel(null); });
        hooks.registerReturn("throwing", method("integer", "(I)I"), value -> { throw new IllegalStateException("expected"); });
        Class<?> type = transformed(hooks);
        assertEquals(6, type.getMethod("integer", int.class).invoke(null, 3));
        assertEquals(8, type.getMethod("integer", int.class).invoke(null, 4)); assertEquals(1, calls[0]);
    }

    @Test void returnModifiersDoNotRunOnExceptionsAndRegistrationRejectsInvalidTargets() throws Exception {
        HookRegistry hooks = new HookRegistry(); int[] returns = {0};
        hooks.registerReturn("return", method("integer", "(I)I"), value -> { returns[0]++; return value; });
        Class<?> type = transformed(hooks);
        assertThrows(InvocationTargetException.class, () -> type.getMethod("integer", int.class).invoke(null, -1));
        assertEquals(0, returns[0]);
        HookRegistry invalid = new HookRegistry();
        assertThrows(IllegalArgumentException.class, () -> invalid.registerReturn("void", method("action", "(Z)V"), value -> value));
        assertThrows(IllegalArgumentException.class, () -> invalid.registerArgument("index", method("integer", "(I)I"), 1, value -> value));
    }
}
