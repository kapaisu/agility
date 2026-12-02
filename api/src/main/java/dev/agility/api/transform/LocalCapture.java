package dev.agility.api.transform;

/** An explicit JVM local slot and its expected descriptor, checked at each selected site. */
public record LocalCapture(int slot, String descriptor) {
    public LocalCapture {
        if (slot < 0) { throw new IllegalArgumentException("Local slot must be nonnegative"); }
        new FieldTarget("capture.Local", "value", descriptor);
    }
}
