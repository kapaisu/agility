package dev.agility.api.transform;

/** Exact runtime field owner, name and JVM field descriptor. */
public record FieldTarget(String className, String fieldName, String descriptor) {
    public FieldTarget {
        // Reuse binary-name and member-name validation, without loading game classes.
        new MethodTarget(className, fieldName, "()V");
        if (descriptor == null || !descriptor.matches("(?:[ZBCSIJFD]|L[A-Za-z0-9_$/]+;|\\[+(?:[ZBCSIJFD]|L[A-Za-z0-9_$/]+;))")) {
            throw new IllegalArgumentException("Invalid field descriptor: " + descriptor);
        }
    }
}
