package dev.agility.api.transform;

/** Values of explicitly captured local slots at an instruction site. No operand-stack access. */
public final class InstructionContext {
    private final Object receiver;
    private final int[] slots;
    private final Object[] values;
    private final Object[] originalValues;
    private final Class<?>[] types;
    public InstructionContext(Object receiver, int[] slots, Object[] values) {
        this(receiver, slots, values, defaultTypes(values));
    }
    public InstructionContext(Object receiver, int[] slots, Object[] values, Class<?>[] types) {
        if (slots.length != values.length) { throw new IllegalArgumentException("Capture lengths differ"); }
        if (slots.length != types.length) { throw new IllegalArgumentException("Capture type lengths differ"); }
        this.receiver = receiver; this.slots = slots.clone(); this.values = values.clone();
        this.originalValues = this.values.clone(); this.types = types.clone();
    }
    public Object receiver() { return receiver; }
    public <T> T receiver(Class<T> type) { return type.cast(receiver); }
    public int localCount() { return slots.length; }
    public Object local(int slot) {
        for (int i = 0; i < slots.length; i++) { if (slots[i] == slot) { return values[i]; } }
        throw new IllegalArgumentException("Local slot was not captured: " + slot);
    }
    public <T> T local(int slot, Class<T> type) { return type.cast(local(slot)); }
    /** Replace a captured local value. The new value is written back before execution resumes. */
    public void setLocal(int slot, Object value) {
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == slot) {
                Class<?> expected = types[i];
                Class<?> accepted = expected.isPrimitive() ? boxed(expected) : expected;
                if (value != null && !accepted.isInstance(value)) {
                    throw new IllegalArgumentException("Local slot " + slot + " requires " + types[i].getTypeName());
                }
                if (value == null && types[i].isPrimitive()) {
                    throw new IllegalArgumentException("Primitive local slot " + slot + " cannot be null");
                }
                values[i] = value;
                return;
            }
        }
        throw new IllegalArgumentException("Local slot was not captured: " + slot);
    }
    /** Restore the captured values, for example after a callback fails partway through. */
    public void discardChanges() { System.arraycopy(originalValues, 0, values, 0, values.length); }
    private static Class<?> boxed(Class<?> type) {
        if (type == boolean.class) { return Boolean.class; }
        if (type == byte.class) { return Byte.class; }
        if (type == char.class) { return Character.class; }
        if (type == short.class) { return Short.class; }
        if (type == int.class) { return Integer.class; }
        if (type == float.class) { return Float.class; }
        if (type == long.class) { return Long.class; }
        if (type == double.class) { return Double.class; }
        throw new IllegalArgumentException("Unsupported primitive local type: " + type);
    }
    private static Class<?>[] defaultTypes(Object[] values) {
        Class<?>[] result = new Class<?>[values.length];
        for (int i = 0; i < values.length; i++) { result[i] = values[i] == null ? Object.class : values[i].getClass(); }
        return result;
    }
}
