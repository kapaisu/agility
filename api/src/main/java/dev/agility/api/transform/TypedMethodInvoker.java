package dev.agility.api.transform;

/** Checked return type; invocation arguments still follow the exact target descriptor. */
@FunctionalInterface
public interface TypedMethodInvoker<T> {
    T invoke(Object receiver, Object... arguments) throws Throwable;
}
