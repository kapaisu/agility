package dev.agility.api.thread;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;

public interface ClientScheduler {
    boolean isClientThread();
    @CallbackThread(CallbackThread.Domain.CLIENT)
    CompletableFuture<Void> execute(Runnable work);
    @CallbackThread(CallbackThread.Domain.CLIENT)
    <T> CompletableFuture<T> submit(Callable<T> work);
}
