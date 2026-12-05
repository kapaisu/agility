package dev.agility.api.transform;

public interface FieldAccessor {
    Object get(Object receiver);
    void set(Object receiver, Object value);
}
