package dev.agility.api.transform;

/** Lazy exact method invocation. Null receiver for static methods. */
@FunctionalInterface
public interface MethodInvoker {
    Object invoke(Object receiver, Object... arguments) throws Throwable;
}
