package dev.agility.api.thread;

/** Allocation-free checks after construction. A guard never queues or transfers work. */
public final class ThreadGuard {
    private final Thread owner = Thread.currentThread();
    private final String operation;
    public ThreadGuard(String operation) { this.operation = java.util.Objects.requireNonNull(operation); }
    public boolean isOwnerThread() { return Thread.currentThread() == owner; }
    public void check() {
        if (!isOwnerThread()) { throw new IllegalStateException(operation + " requires thread '" + owner.getName()
                + "', called from '" + Thread.currentThread().getName() + "'"); }
    }
}
