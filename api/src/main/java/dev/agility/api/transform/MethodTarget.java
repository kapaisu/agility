package dev.agility.api.transform;

public record MethodTarget(String className, String methodName, String descriptor) {
    public MethodTarget {
        if (className == null || !className.matches("[A-Za-z_$][\\w$]*(\\.[A-Za-z_$][\\w$]*)*")) {
            throw new IllegalArgumentException("Invalid binary class name: " + className);
        }
        if (methodName == null || !methodName.matches("[A-Za-z_$][\\w$]*")) {
            throw new IllegalArgumentException("Invalid hook method: " + methodName);
        }
        if (descriptor == null || !descriptor.startsWith("(") || !descriptor.contains(")")) {
            throw new IllegalArgumentException("A JVM method descriptor is required");
        }
    }
}
