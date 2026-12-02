package dev.agility.loader;

import dev.agility.api.thread.ClientScheduler;
import java.util.ArrayDeque;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;

/** Bounded shared FIFO. Only submissions take the queue lock; callbacks execute outside it. */
final class ClientTasks {
    static final int CAPACITY = 1024;
    private final Thread owner = Thread.currentThread();
    private final ArrayDeque<Work<?>> queue = new ArrayDeque<>();

    ClientScheduler scoped(ClassLoader loader) {
        return new ClientScheduler() {
            @Override public boolean isClientThread() { return Thread.currentThread() == owner; }
            @Override public CompletableFuture<Void> execute(Runnable work) {
                Objects.requireNonNull(work);
                return submit(() -> { work.run(); return null; });
            }
            @Override public <T> CompletableFuture<T> submit(Callable<T> work) {
                Objects.requireNonNull(work);
                Work<T> task = new Work<>(work, loader);
                synchronized (queue) {
                    if (queue.size() >= CAPACITY) {
                        task.result.completeExceptionally(new RejectedExecutionException("Agility client queue is full (" + CAPACITY + ")"));
                    } else { queue.addLast(task); }
                }
                return task.result;
            }
        };
    }

    void drain() {
        if (Thread.currentThread() != owner) { throw new IllegalStateException("Client queue must be drained on the client thread"); }
        Work<?>[] snapshot;
        synchronized (queue) {
            if (queue.isEmpty()) { return; }
            snapshot = queue.toArray(Work<?>[]::new); queue.clear();
        }
        // A task that enqueues itself waits for another tick; no recursive queue-drain loop.
        for (Work<?> work : snapshot) { work.run(); }
    }

    private static final class Work<T> {
        final CompletableFuture<T> result = new CompletableFuture<>();
        final Callable<T> callback;
        final ClassLoader loader;
        Work(Callable<T> callback, ClassLoader loader) { this.callback = callback; this.loader = loader; }
        void run() {
            if (result.isDone()) { return; }
            Thread thread = Thread.currentThread(); ClassLoader previous = thread.getContextClassLoader();
            if (loader != null && previous != loader) { thread.setContextClassLoader(loader); }
            try { result.complete(callback.call()); }
            catch (Exception failure) { result.completeExceptionally(failure); }
            catch (Error failure) { result.completeExceptionally(failure); throw failure; }
            finally { if (thread.getContextClassLoader() != previous) { thread.setContextClassLoader(previous); } }
        }
    }
}
