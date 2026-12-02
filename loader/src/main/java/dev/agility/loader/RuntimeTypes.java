package dev.agility.loader;

import org.objectweb.asm.Type;

/** Runtime-only value checks. Never resolve Minecraft classes while registering a hook. */
final class RuntimeTypes {
    private RuntimeTypes() {}

    static void check(Type type, Object value) throws ClassNotFoundException {
        boolean valid = switch (type.getSort()) {
            case Type.VOID -> value == null;
            case Type.BOOLEAN -> value instanceof Boolean;
            case Type.BYTE -> value instanceof Byte;
            case Type.CHAR -> value instanceof Character;
            case Type.SHORT -> value instanceof Short;
            case Type.INT -> value instanceof Integer;
            case Type.FLOAT -> value instanceof Float;
            case Type.LONG -> value instanceof Long;
            case Type.DOUBLE -> value instanceof Double;
            case Type.OBJECT, Type.ARRAY -> value == null || Class.forName(
                    type.getSort() == Type.ARRAY ? type.getDescriptor().replace('/', '.') : type.getClassName(),
                    false, RuntimeTypes.class.getClassLoader()).isInstance(value);
            default -> false;
        };
        if (!valid) { throw new IllegalArgumentException("Replacement must match " + type.getDescriptor()
                + "; got " + (value == null ? "null" : value.getClass().getName())); }
    }
}
