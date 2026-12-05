package dev.agility.api.transform;

@FunctionalInterface
public interface TypedMethodInvoker<T> {
    T invoke(Object receiver, Object... arguments) throws Throwable;
}
