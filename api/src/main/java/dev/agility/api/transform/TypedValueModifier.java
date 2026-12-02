package dev.agility.api.transform;

@FunctionalInterface
public interface TypedValueModifier<T> {
    T modify(T original) throws Exception;
}
