package dev.agility.api.transform;

/** Operands for a replaced call/field instruction, not the enclosing method's arguments. */
public final class RedirectContext {
    private final Object receiver;
    private final Object[] arguments;
    public RedirectContext(Object receiver, Object[] arguments) {
        this.receiver = receiver; this.arguments = arguments.clone();
    }
    /** Null for static operations. */
    public Object receiver() { return receiver; }
    public <T> T receiver(Class<T> type) { return type.cast(receiver); }
    /** Call arguments, zero for field reads, one for field writes. */
    public int argumentCount() { return arguments.length; }
    public Object argument(int index) { return arguments[index]; }
    public <T> T argument(int index, Class<T> type) { return type.cast(arguments[index]); }
}
