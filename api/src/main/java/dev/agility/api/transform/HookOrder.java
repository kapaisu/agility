package dev.agility.api.transform;

public record HookOrder(int priority) {
    public static final HookOrder DEFAULT = new HookOrder(1000);
}
