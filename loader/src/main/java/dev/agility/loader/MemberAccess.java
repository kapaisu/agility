package dev.agility.loader;

import dev.agility.api.transform.FieldAccessor;
import dev.agility.api.transform.FieldTarget;
import dev.agility.api.transform.MethodInvoker;
import dev.agility.api.transform.MethodTarget;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Modifier;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;
import org.objectweb.asm.Type;

/** Lazy handles: creating an accessor/invoker during bootstrap never loads its target. */
final class MemberAccess {
    private MemberAccess() {}

    static void checkOwner(String binary) {
        if (binary.startsWith("java.") || binary.startsWith("javax.") || binary.startsWith("jdk.")
                || binary.startsWith("sun.") || binary.startsWith("dev.agility.")) {
            throw new IllegalArgumentException("Target is reserved: " + binary);
        }
    }

    static FieldAccessor accessor(FieldTarget target) {
        checkOwner(target.className());
        return new FieldAccessor() {
            private record Resolved(VarHandle handle, boolean isStatic, boolean isFinal, boolean isVolatile) {}
            private volatile Resolved resolved;
            private Resolved resolve() {
                Resolved value = resolved;
                if (value != null) { return value; }
                synchronized (this) {
                    if (resolved != null) { return resolved; }
                    try {
                        Class<?> owner = Class.forName(target.className(), false, MemberAccess.class.getClassLoader());
                        Field field = field(owner, target, new HashSet<>());
                        if (field == null) { throw new IllegalArgumentException("Missing field or descriptor mismatch: " + target); }
                        MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(field.getDeclaringClass(), MethodHandles.lookup());
                        resolved = new Resolved(lookup.unreflectVarHandle(field), Modifier.isStatic(field.getModifiers()),
                                Modifier.isFinal(field.getModifiers()), Modifier.isVolatile(field.getModifiers()));
                        return resolved;
                    } catch (ReflectiveOperationException exception) { throw new IllegalStateException("Cannot resolve field " + target, exception); }
                }
            }
            @Override public Object get(Object receiver) {
                Resolved value = resolve();
                if (value.isStatic) { return value.isVolatile ? value.handle.getVolatile() : value.handle.get(); }
                return value.isVolatile ? value.handle.getVolatile(receiver) : value.handle.get(receiver);
            }
            @Override public void set(Object receiver, Object replacement) {
                Resolved value = resolve();
                if (value.isFinal) { throw new IllegalArgumentException("Cannot write final field " + target); }
                if (value.isStatic) {
                    if (value.isVolatile) { value.handle.setVolatile(replacement); } else { value.handle.set(replacement); }
                } else if (value.isVolatile) { value.handle.setVolatile(receiver, replacement); }
                else { value.handle.set(receiver, replacement); }
            }
        };
    }

    static MethodInvoker invoker(MethodTarget target) {
        HookRegistry.validate(target);
        return new MethodInvoker() {
            private record Resolved(MethodHandle handle, boolean isStatic) {}
            private volatile Resolved resolved;
            private Resolved resolve() throws ReflectiveOperationException {
                if (resolved != null) { return resolved; }
                synchronized (this) {
                    if (resolved != null) { return resolved; }
                    Class<?> owner = Class.forName(target.className(), false, MemberAccess.class.getClassLoader());
                    Method method = method(owner, target, new HashSet<>());
                    if (method != null) {
                            MethodHandle handle = MethodHandles.privateLookupIn(method.getDeclaringClass(), MethodHandles.lookup()).unreflect(method)
                                    .asSpreader(Object[].class, method.getParameterCount());
                            boolean isStatic = Modifier.isStatic(method.getModifiers());
                            MethodType type = isStatic ? MethodType.methodType(Object.class, Object[].class)
                                    : MethodType.methodType(Object.class, Object.class, Object[].class);
                            resolved = new Resolved(handle.asType(type), isStatic);
                            return resolved;
                    }
                    throw new NoSuchMethodException(target.toString());
                }
            }
            @Override public Object invoke(Object receiver, Object... arguments) throws Throwable {
                Resolved value = resolve();
                return value.isStatic ? (Object) value.handle.invokeExact(arguments)
                        : (Object) value.handle.invokeExact(receiver, arguments);
            }
        };
    }

    private static Field field(Class<?> owner, FieldTarget target, Set<Class<?>> visited) {
        if (owner == null || !visited.add(owner)) { return null; }
        for (Field field : owner.getDeclaredFields()) {
            if (field.getName().equals(target.fieldName()) && Type.getDescriptor(field.getType()).equals(target.descriptor())) { return field; }
        }
        for (Class<?> parent : owner.getInterfaces()) {
            Field found = field(parent, target, visited); if (found != null) { return found; }
        }
        return field(owner.getSuperclass(), target, visited);
    }

    private static Method method(Class<?> owner, MethodTarget target, Set<Class<?>> visited) {
        if (owner == null || !visited.add(owner)) { return null; }
        for (Method method : owner.getDeclaredMethods()) {
            if (method.getName().equals(target.methodName()) && Type.getMethodDescriptor(method).equals(target.descriptor())) { return method; }
        }
        Method inherited = method(owner.getSuperclass(), target, visited);
        if (inherited != null) { return inherited; }
        for (Class<?> parent : owner.getInterfaces()) {
            Method found = method(parent, target, visited); if (found != null) { return found; }
        }
        return null;
    }
}
