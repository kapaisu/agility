package dev.agility.api;

@FunctionalInterface
public interface TickCallback {
    /** Monotonic client tick number, including ticks when no world is open. */
    void run(long tick) throws Exception;
}
