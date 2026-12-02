package dev.agility.api.transform;

/** Startup-only registration. No Minecraft classes may be loaded during bootstrap. */
@dev.agility.api.thread.ThreadConfined(dev.agility.api.thread.CallbackThread.Domain.STARTUP)
public interface BootstrapContext {
    String modId();
    String minecraftVersion();
    /** Supported aliases: client.tick and client.frame. Other targets can be specified explicitly. */
    MethodTarget resolveMethod(String alias);
    default FieldTarget resolveField(String alias) {
        throw new UnsupportedOperationException("Mapped field aliases are unavailable in this host");
    }
    /** Observe selected original instruction sites without capturing locals. */
    @dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.TARGET_METHOD)
    default void hook(String name, MethodTarget target, InjectionSite site, HookOrder order, Runnable callback) {
        throw new UnsupportedOperationException("Instruction sites are unavailable in this host");
    }
    @dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.TARGET_METHOD)
    default void hook(String name, MethodTarget target, InjectionSite site, Runnable callback) {
        hook(name, target, site, HookOrder.DEFAULT, callback);
    }
    /** Capture explicitly selected, initialized local slots; invalid captures fail preflight. */
    @dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.TARGET_METHOD)
    default void capture(String name, MethodTarget target, InjectionSite site, java.util.List<LocalCapture> locals,
                         HookOrder order, InstructionCallback callback) {
        throw new UnsupportedOperationException("Local capture is unavailable in this host");
    }
    @dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.TARGET_METHOD)
    default void capture(String name, MethodTarget target, InjectionSite site, java.util.List<LocalCapture> locals, InstructionCallback callback) {
        capture(name, target, site, locals, HookOrder.DEFAULT, callback);
    }
    /** Replace an INVOKE or FIELD operation. Overlapping redirects fail preflight. */
    @dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.TARGET_METHOD)
    default void redirect(String name, MethodTarget target, InjectionSite site, HookOrder order, RedirectCallback callback) {
        throw new UnsupportedOperationException("Instruction redirects are unavailable in this host");
    }
    @dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.TARGET_METHOD)
    default void redirect(String name, MethodTarget target, InjectionSite site, RedirectCallback callback) {
        redirect(name, target, site, HookOrder.DEFAULT, callback);
    }
    /** Callback runs on the target method's thread. It must not capture uninitialized client state. */
    @dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.TARGET_METHOD)
    void hook(String name, MethodTarget target, HookPoint point, Runnable callback);
    @dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.TARGET_METHOD)
    default void hook(String name, MethodTarget target, HookPoint point, HookOrder order, Runnable callback) {
        if (!order.equals(HookOrder.DEFAULT)) { throw new UnsupportedOperationException("Hook priorities are unavailable in this host"); }
        hook(name, target, point, callback);
    }

    /** Cancellable HEAD injection. Cancellation skips the body and later hooks for that invocation. */
    @dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.TARGET_METHOD)
    default void inject(String name, MethodTarget target, InjectionCallback callback) {
        throw new UnsupportedOperationException("Cancellable injections are unavailable in this host");
    }
    @dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.TARGET_METHOD)
    default void inject(String name, MethodTarget target, HookOrder order, InjectionCallback callback) {
        if (!order.equals(HookOrder.DEFAULT)) { throw new UnsupportedOperationException("Hook priorities are unavailable in this host"); }
        inject(name, target, callback);
    }
    /** Modify an entry argument before the body. Index excludes the receiver. */
    @dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.TARGET_METHOD)
    default void modifyArgument(String name, MethodTarget target, int index, ValueModifier callback) {
        throw new UnsupportedOperationException("Argument modifiers are unavailable in this host");
    }
    @dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.TARGET_METHOD)
    default void modifyArgument(String name, MethodTarget target, int index, HookOrder order, ValueModifier callback) {
        if (!order.equals(HookOrder.DEFAULT)) { throw new UnsupportedOperationException("Hook priorities are unavailable in this host"); }
        modifyArgument(name, target, index, callback);
    }
    /** Modify every normal return. Void methods cannot be targeted. */
    @dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.TARGET_METHOD)
    default void modifyReturn(String name, MethodTarget target, ValueModifier callback) {
        throw new UnsupportedOperationException("Return modifiers are unavailable in this host");
    }
    @dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.TARGET_METHOD)
    default void modifyReturn(String name, MethodTarget target, HookOrder order, ValueModifier callback) {
        if (!order.equals(HookOrder.DEFAULT)) { throw new UnsupportedOperationException("Hook priorities are unavailable in this host"); }
        modifyReturn(name, target, callback);
    }
    default FieldAccessor accessor(FieldTarget target) {
        throw new UnsupportedOperationException("Field accessors are unavailable in this host");
    }
    default MethodInvoker invoker(MethodTarget target) {
        throw new UnsupportedOperationException("Method invokers are unavailable in this host");
    }

    @dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.TARGET_METHOD)
    default <T> void modifyArgument(String name, MethodTarget target, int index, Class<T> type, TypedValueModifier<T> callback) {
        modifyArgument(name, target, index, HookOrder.DEFAULT, type, callback);
    }
    @dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.TARGET_METHOD)
    default <T> void modifyArgument(String name, MethodTarget target, int index, HookOrder order, Class<T> type, TypedValueModifier<T> callback) {
        var descriptor = java.lang.constant.MethodTypeDesc.ofDescriptor(target.descriptor());
        if (index < 0 || index >= descriptor.parameterCount()) { throw new IllegalArgumentException("Argument index out of range: " + index); }
        TypedValues.requireType(descriptor.parameterType(index).descriptorString(), type);
        modifyArgument(name, target, index, order, TypedValues.modifier(type, callback));
    }
    @dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.TARGET_METHOD)
    default <T> void modifyReturn(String name, MethodTarget target, Class<T> type, TypedValueModifier<T> callback) {
        modifyReturn(name, target, HookOrder.DEFAULT, type, callback);
    }
    @dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.TARGET_METHOD)
    default <T> void modifyReturn(String name, MethodTarget target, HookOrder order, Class<T> type, TypedValueModifier<T> callback) {
        TypedValues.requireType(java.lang.constant.MethodTypeDesc.ofDescriptor(target.descriptor()).returnType().descriptorString(), type);
        modifyReturn(name, target, order, TypedValues.modifier(type, callback));
    }
    default <T> TypedFieldAccessor<T> accessor(FieldTarget target, Class<T> type) {
        TypedValues.requireType(target.descriptor(), type);
        FieldAccessor delegate = accessor(target);
        return new TypedFieldAccessor<>() {
            @Override public T get(Object receiver) { return type.cast(delegate.get(receiver)); }
            @Override public void set(Object receiver, T value) { delegate.set(receiver, type.cast(value)); }
        };
    }
    default <T> TypedMethodInvoker<T> invoker(MethodTarget target, Class<T> type) {
        TypedValues.requireType(java.lang.constant.MethodTypeDesc.ofDescriptor(target.descriptor()).returnType().descriptorString(), type);
        MethodInvoker delegate = invoker(target);
        return (receiver, arguments) -> type.cast(delegate.invoke(receiver, arguments));
    }
}
