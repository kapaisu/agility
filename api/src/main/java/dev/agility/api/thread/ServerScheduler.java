package dev.agility.api.thread;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;

public interface ServerScheduler {
    boolean isServerThread();
    @CallbackThread(CallbackThread.Domain.SERVER)
    CompletableFuture<Void> execute(Runnable work);
    @CallbackThread(CallbackThread.Domain.SERVER)
    <T> CompletableFuture<T> submit(Callable<T> work);
}
