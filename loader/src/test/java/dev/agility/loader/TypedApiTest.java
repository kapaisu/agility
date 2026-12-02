package dev.agility.loader;

import dev.agility.api.transform.*;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TypedApiTest {
    private static final class Context implements BootstrapContext {
        final HookRegistry hooks = new HookRegistry();
        @Override public String modId() { return "typed_test"; }
        @Override public String minecraftVersion() { return "1.21.11"; }
        @Override public MethodTarget resolveMethod(String alias) { throw new UnsupportedOperationException(alias); }
        @Override public void hook(String name, MethodTarget target, HookPoint point, Runnable callback) { hooks.register(name, target, point, callback); }
        @Override public void modifyArgument(String name, MethodTarget target, int index, HookOrder order, ValueModifier callback) {
            hooks.registerArgument(name, target, index, order, callback);
        }
        @Override public void modifyReturn(String name, MethodTarget target, HookOrder order, ValueModifier callback) {
            hooks.registerReturn(name, target, order, callback);
        }
        @Override public FieldAccessor accessor(FieldTarget target) { return MemberAccess.accessor(target); }
        @Override public MethodInvoker invoker(MethodTarget target) { return MemberAccess.invoker(target); }
    }

    @Test void typedModifiersExecuteWithoutObjectCastsAndValidateDeclaredTypes() throws Exception {
        Context context = new Context();
        var target = new MethodTarget("transformfixture.Target", "integer", "(I)I");
        context.modifyArgument("argument", target, 0, Integer.class, value -> value + 2);
        context.modifyReturn("result", target, new HookOrder(2000), Integer.class, value -> value * 3);
        assertThrows(IllegalArgumentException.class, () -> context.modifyReturn("wrong", target, String.class, value -> value));
        assertThrows(IllegalArgumentException.class, () -> context.modifyReturn("primitive", target, int.class, value -> value));
        byte[] original;
        try (var input = getClass().getClassLoader().getResourceAsStream("transformfixture/Target.class")) {
            assertNotNull(input); original = input.readAllBytes();
        }
        byte[] bytes = context.hooks.transform(original); context.hooks.freeze();
        Class<?> type = new ClassLoader(getClass().getClassLoader()) {
            Class<?> define() { return defineClass("transformfixture.Target", bytes, 0, bytes.length); }
        }.define();
        assertEquals(30, type.getMethod("integer", int.class).invoke(null, 3));
    }

    @Test void typedAccessorsAndInvokerResultsUseCheckedTypes() throws Throwable {
        Context context = new Context();
        Object receiver = Class.forName("transformfixture.Target").getConstructor().newInstance();
        var field = new FieldTarget("transformfixture.Target", "secret", "I");
        TypedFieldAccessor<Integer> accessor = context.accessor(field, Integer.class);
        accessor.set(receiver, 31); assertEquals(31, accessor.get(receiver));
        assertThrows(IllegalArgumentException.class, () -> context.accessor(field, Long.class));
        var method = new MethodTarget("transformfixture.Target", "hidden", "(I)Ljava/lang/String;");
        TypedMethodInvoker<String> invoker = context.invoker(method, String.class);
        assertEquals("secret7", invoker.invoke(receiver, 7));
        assertThrows(IllegalArgumentException.class, () -> context.invoker(method, Integer.class));
    }

    @Test void descriptorChecksDoNotResolveUnrelatedGameTypes() {
        Context context = new Context();
        var symbolic = new MethodTarget("transformfixture.Target", "notLoaded", "(Lmissing/GameType;J)I");
        assertDoesNotThrow(() -> context.modifyArgument("wide", symbolic, 1, Long.class, value -> value + 1));
        assertThrows(IllegalArgumentException.class, () -> context.modifyArgument("bad-index", symbolic, 2, Long.class, value -> value));
        var call = new InjectionContext("receiver", new Object[]{3, Path.of("config")});
        assertEquals(3, call.argument(0, Integer.class));
        assertEquals("receiver", call.receiver(String.class));
        assertThrows(ClassCastException.class, () -> call.argument(0, String.class));
    }
}
