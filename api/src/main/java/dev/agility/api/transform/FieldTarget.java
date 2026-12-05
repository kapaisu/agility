package dev.agility.api.transform;

public record FieldTarget(String className, String fieldName, String descriptor) {
    public FieldTarget {
        new MethodTarget(className, fieldName, "()V");
        if (descriptor == null || !descriptor.matches("(?:[ZBCSIJFD]|L[A-Za-z0-9_$/]+;|\\[+(?:[ZBCSIJFD]|L[A-Za-z0-9_$/]+;))")) {
            throw new IllegalArgumentException("Invalid field descriptor: " + descriptor);
        }
    }
}
