package dev.agility.api;

@FunctionalInterface
public interface TickCallback {
    void run(long tick) throws Exception;
}
