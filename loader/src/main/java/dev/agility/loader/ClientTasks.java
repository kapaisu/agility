package dev.agility.loader;

import dev.agility.api.thread.ClientScheduler;
import dev.agility.api.thread.ServerScheduler;
import java.util.ArrayDeque;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;

final class ClientTasks {
    static final int CAPACITY = 1024;
    private final Thread owner = Thread.currentThread();
    private final ArrayDeque<Work<?>> queue = new ArrayDeque<>();
    private final long budgetNanos;
    private long submitted, rejected, maxDepth;
    private long executed, deferred, overruns, drains, executionNanos, maxDrainNanos;

    ClientTasks() { this(0); }

    ClientTasks(long budgetNanos) {
        if (budgetNanos < 0) { throw new IllegalArgumentException("Task budget must be >= 0"); }
        this.budgetNanos = budgetNanos;
    }

    record Stats(long budgetNanos, long depth, long maxDepth, long submitted, long executed, long deferred,
                 long rejected, long overruns, long drains, long executionNanos, long maxDrainNanos) {}

    Stats stats() {
        synchronized (queue) {
            return new Stats(budgetNanos, queue.size(), maxDepth, submitted, executed, deferred, rejected, overruns,
                    drains, executionNanos, maxDrainNanos);
        }
    }

    ClientScheduler scoped(ClassLoader loader) {
        return new ClientScheduler() {
            @Override public boolean isClientThread() { return Thread.currentThread() == owner; }
            @Override public CompletableFuture<Void> execute(Runnable work) {
                Objects.requireNonNull(work);
                return enqueue(() -> { work.run(); return null; }, loader);
            }
            @Override public <T> CompletableFuture<T> submit(Callable<T> work) { return enqueue(work, loader); }
        };
    }

    ServerScheduler serverScoped(ClassLoader loader) {
        return new ServerScheduler() {
            @Override public boolean isServerThread() { return Thread.currentThread() == owner; }
            @Override public CompletableFuture<Void> execute(Runnable work) {
                Objects.requireNonNull(work);
                return enqueue(() -> { work.run(); return null; }, loader);
            }
            @Override public <T> CompletableFuture<T> submit(Callable<T> work) { return enqueue(work, loader); }
        };
    }

    private <T> CompletableFuture<T> enqueue(Callable<T> work, ClassLoader loader) {
        Objects.requireNonNull(work);
        Work<T> task = new Work<>(work, loader);
        synchronized (queue) {
            if (queue.size() >= CAPACITY) {
                rejected++;
                task.result.completeExceptionally(new RejectedExecutionException("Agility task queue is full (" + CAPACITY + ")"));
            } else {
                queue.addLast(task);
                submitted++;
                maxDepth = Math.max(maxDepth, queue.size());
            }
        }
        return task.result;
    }

    void drain() {
        if (Thread.currentThread() != owner) { throw new IllegalStateException("The task queue must be drained on the game thread"); }
        int pending;
        synchronized (queue) { pending = queue.size(); }
        if (pending == 0) { return; }
        long started = System.nanoTime();
        long elapsed = 0;
        int ran = 0;
        while (ran < pending && (ran == 0 || budgetNanos == 0 || elapsed < budgetNanos)) {
            Work<?> work;
            synchronized (queue) { work = queue.pollFirst(); }
            work.run();
            ran++;
            elapsed = System.nanoTime() - started;
        }
        synchronized (queue) {
            drains++;
            executed += ran;
            deferred += pending - ran;
            executionNanos += elapsed;
            maxDrainNanos = Math.max(maxDrainNanos, elapsed);
            if (budgetNanos > 0 && elapsed > budgetNanos) { overruns++; }
        }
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
