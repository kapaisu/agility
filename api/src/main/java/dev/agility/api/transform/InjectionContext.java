package dev.agility.api.transform;

/** Per-call state for a synchronous HEAD injection. Argument values are boxed and read-only. */
public final class InjectionContext {
    private final Object receiver;
    private final Object[] arguments;
    private boolean cancelled;
    private Object returnValue;

    public InjectionContext(Object receiver, Object[] arguments) {
        this.receiver = receiver;
        this.arguments = arguments.clone();
    }

    /** Null for a static method. */
    public Object receiver() { return receiver; }
    public <T> T receiver(Class<T> type) { return type.cast(receiver); }
    public int argumentCount() { return arguments.length; }
    public Object argument(int index) { return arguments[index]; }
    public <T> T argument(int index, Class<T> type) { return type.cast(arguments[index]); }
    /** Cancel a void method; for a non-void method use cancel(returnValue). */
    public void cancel() { cancel(null); }
    public void cancel(Object value) { cancelled = true; returnValue = value; }
    public boolean cancelled() { return cancelled; }
    public Object returnValue() { return returnValue; }
}
