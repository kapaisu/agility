package dev.agility.api.transform;

public interface TypedFieldAccessor<T> {
    T get(Object receiver);
    void set(Object receiver, T value);
}
