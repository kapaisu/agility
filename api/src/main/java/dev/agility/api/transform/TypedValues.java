package dev.agility.api.transform;

import java.util.Map;
import java.util.Objects;

/** Descriptor checks do not resolve or initialize game classes. */
final class TypedValues {
    private static final Map<Class<?>, String> PRIMITIVES = Map.of(
            Boolean.class, "Z", Byte.class, "B", Character.class, "C", Short.class, "S", Integer.class, "I",
            Long.class, "J", Float.class, "F", Double.class, "D", Void.class, "V");
    private TypedValues() {}

    static void requireType(String descriptor, Class<?> type) {
        Objects.requireNonNull(type, "type");
        if (type.isPrimitive() || (!descriptor.equals(type.descriptorString()) && !descriptor.equals(PRIMITIVES.get(type)))) {
            throw new IllegalArgumentException("Expected " + descriptor + "; typed API received " + type.getName()
                    + ". Use the exact reference type or boxed primitive class.");
        }
    }

    static <T> ValueModifier modifier(Class<T> type, TypedValueModifier<T> callback) {
        Objects.requireNonNull(callback, "callback");
        return original -> type.cast(callback.modify(type.cast(original)));
    }
}
