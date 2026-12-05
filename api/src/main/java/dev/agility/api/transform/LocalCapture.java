package dev.agility.api.transform;

public record LocalCapture(int slot, String descriptor) {
    public LocalCapture {
        if (slot < 0) { throw new IllegalArgumentException("Local slot must be nonnegative"); }
        new FieldTarget("capture.Local", "value", descriptor);
    }
}
