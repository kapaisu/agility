package dev.agility.api;

public interface Subscription extends AutoCloseable {
    @Override
    void close();

    boolean isActive();
}
