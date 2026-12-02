package dev.agility.api.transform;

/** Lazy field access. Null receiver for static fields. Final fields cannot be written. */
public interface FieldAccessor {
    Object get(Object receiver);
    void set(Object receiver, Object value);
}
