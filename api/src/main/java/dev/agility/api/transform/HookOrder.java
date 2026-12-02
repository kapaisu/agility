package dev.agility.api.transform;

/** Higher priority executes first. Ties preserve dependency order, then registration order. */
public record HookOrder(int priority) {
    public static final HookOrder DEFAULT = new HookOrder(1000);
}
