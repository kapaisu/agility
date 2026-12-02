package dev.agility.api.transform;

import java.util.Objects;

/** Selects original bytecode instructions. Ordinal -1 means all matches, otherwise zero-based. */
public record InjectionSite(Kind kind, MethodTarget method, FieldTarget field, FieldOperation operation,
                            Object constant, int ordinal, Shift shift) {
    public enum Kind { HEAD, RETURN, TAIL, INVOKE, FIELD, CONSTANT }
    public enum Shift { BEFORE, AFTER }
    public enum FieldOperation { READ, WRITE }

    public InjectionSite {
        Objects.requireNonNull(kind); Objects.requireNonNull(shift);
        if (ordinal < -1) { throw new IllegalArgumentException("Ordinal must be -1 or nonnegative"); }
        if ((kind == Kind.INVOKE) != (method != null)
                || (kind == Kind.FIELD) != (field != null && operation != null)
                || (kind != Kind.FIELD && (field != null || operation != null))) {
            throw new IllegalArgumentException("Site selector does not match its kind");
        }
        if (kind == Kind.CONSTANT) {
            if (constant != null && !(constant instanceof Integer || constant instanceof Long
                    || constant instanceof Float || constant instanceof Double || constant instanceof String)) {
                throw new IllegalArgumentException("Constants must be null, int, long, float, double or String");
            }
        } else if (constant != null) { throw new IllegalArgumentException("Only CONSTANT sites accept a constant"); }
        if ((kind == Kind.HEAD || kind == Kind.RETURN || kind == Kind.TAIL) && shift != Shift.BEFORE) {
            throw new IllegalArgumentException("HEAD/RETURN/TAIL support BEFORE only");
        }
    }

    public static InjectionSite head() { return site(Kind.HEAD); }
    public static InjectionSite returns() { return site(Kind.RETURN); }
    /** The final normal return instruction in bytecode order, not every exit. */
    public static InjectionSite tail() { return site(Kind.TAIL); }
    private static InjectionSite site(Kind kind) { return new InjectionSite(kind, null, null, null, null, -1, Shift.BEFORE); }
    public static InjectionSite invoke(MethodTarget method) {
        return new InjectionSite(Kind.INVOKE, Objects.requireNonNull(method), null, null, null, -1, Shift.BEFORE);
    }
    public static InjectionSite field(FieldTarget field, FieldOperation operation) {
        return new InjectionSite(Kind.FIELD, null, Objects.requireNonNull(field), Objects.requireNonNull(operation), null, -1, Shift.BEFORE);
    }
    public static InjectionSite constant(Object value) { return new InjectionSite(Kind.CONSTANT, null, null, null, value, -1, Shift.BEFORE); }
    public InjectionSite ordinal(int value) { return new InjectionSite(kind, method, field, operation, constant, value, shift); }
    public InjectionSite after() { return new InjectionSite(kind, method, field, operation, constant, ordinal, Shift.AFTER); }
}
