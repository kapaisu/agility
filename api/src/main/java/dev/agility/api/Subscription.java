package dev.agility.api;

/** A callback registration. Close on the client thread to cancel it. */
public interface Subscription extends AutoCloseable {
    @Override
    void close();

    boolean isActive();
}
