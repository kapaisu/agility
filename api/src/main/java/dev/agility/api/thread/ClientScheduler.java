package dev.agility.api.thread;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;

/** Thread-safe handoff to the client. Work is always queued, even when submitted on the client. */
public interface ClientScheduler {
    boolean isClientThread();
    /** Runs at a later tick entry. Failure/cancellation is reported through the returned future. */
    @CallbackThread(CallbackThread.Domain.CLIENT)
    CompletableFuture<Void> execute(Runnable work);
    @CallbackThread(CallbackThread.Domain.CLIENT)
    <T> CompletableFuture<T> submit(Callable<T> work);
}
