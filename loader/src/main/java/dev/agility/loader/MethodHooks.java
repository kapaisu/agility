package dev.agility.loader;

import dev.agility.api.transform.InjectionContext;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;

/** Bytecode entrypoints. Dispatch tables are installed once before target class loading. */
public final class MethodHooks {
    record Dispatch(Runnable observer, UnaryOperator<Object> modifier,
                    BiFunction<Object, Object[], InjectionContext> injection,
                    java.util.function.Consumer<dev.agility.api.transform.InstructionContext> capture,
                    BiFunction<Object, Object[], RedirectResult> redirect) {
        Dispatch(Runnable observer, UnaryOperator<Object> modifier, BiFunction<Object, Object[], InjectionContext> injection) {
            this(observer, modifier, injection, null, null);
        }
    }
    public record RedirectResult(boolean replaced, Object value) {}
    private static volatile Dispatch[] callbacks = new Dispatch[0];
    private MethodHooks() {}
    static void install(Dispatch[] installed) { callbacks = installed.clone(); }
    public static dev.agility.api.transform.InstructionContext capture(int id, Object receiver, int[] slots, Object[] values, Class<?>[] types) {
        dev.agility.api.transform.InstructionContext context = new dev.agility.api.transform.InstructionContext(receiver, slots, values, types);
        callbacks[id].capture().accept(context);
        return context;
    }
    public static RedirectResult redirect(int id, Object receiver, Object[] arguments) {
        return callbacks[id].redirect().apply(receiver, arguments);
    }
    public static void invoke(int id) { callbacks[id].observer().run(); }
    public static Object modify(Object value, int id) { return callbacks[id].modifier().apply(value); }
    public static InjectionContext enter(int id, Object receiver, Object[] arguments) {
        return callbacks[id].injection().apply(receiver, arguments);
    }
}
