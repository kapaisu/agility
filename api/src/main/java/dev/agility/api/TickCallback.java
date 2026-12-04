package dev.agility.api;

@FunctionalInterface
public interface TickCallback {
    /** Monotonic game tick number. On the client this includes ticks when no world is open. */
    void run(long tick) throws Exception;
}
