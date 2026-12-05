package dev.agility.api.transform;

@FunctionalInterface
public interface MethodInvoker {
    Object invoke(Object receiver, Object... arguments) throws Throwable;
}
