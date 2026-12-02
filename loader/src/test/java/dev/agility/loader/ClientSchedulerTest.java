package dev.agility.loader;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClientSchedulerTest {
    @Test void workerHandoffRunsOnNextClientTickWithModClassLoaderAndReturnsValues() throws Exception {
        Engine engine = new Engine(0); Thread client = Thread.currentThread();
        ClassLoader loader = new ClassLoader() {};
        var scheduler = engine.context("test", loader).clientScheduler();
        assertTrue(scheduler.isClientThread());
        AtomicReference<CompletableFuture<String>> pending = new AtomicReference<>();
        Thread worker = new Thread(() -> {
            assertFalse(scheduler.isClientThread());
            pending.set(scheduler.submit(() -> {
                assertSame(client, Thread.currentThread()); assertSame(loader, client.getContextClassLoader()); return "ready";
            }));
        });
        ClassLoader original = client.getContextClassLoader(); worker.start(); worker.join();
        assertFalse(pending.get().isDone()); engine.tick();
        assertEquals("ready",pending.get().join()); assertSame(original,client.getContextClassLoader());
    }
    @Test void fifoSnapshotDefersNestedSubmissionsAndReportsFailuresWithoutStoppingOtherWork() {
        Engine engine=new Engine(0); var scheduler=engine.context("test").clientScheduler();
        List<Integer> order=new ArrayList<>();
        scheduler.execute(()->{ order.add(1); scheduler.execute(()->order.add(4)); });
        var failed=scheduler.submit(()->{ throw new IllegalStateException("failure"); });
        scheduler.execute(()->order.add(3));
        assertTrue(order.isEmpty()); engine.tick(); assertEquals(List.of(1,3),order);
        assertInstanceOf(IllegalStateException.class,assertThrows(CompletionException.class,failed::join).getCause());
        engine.tick(); assertEquals(List.of(1,3,4),order);
    }
    @Test void queueIsBoundedAndCancellationSkipsPendingWork() {
        ClientTasks tasks=new ClientTasks(); var scheduler=tasks.scoped(null); int[] executed={0};
        var cancelled=scheduler.execute(()->executed[0]++); cancelled.cancel(false);
        for(int i=1;i<ClientTasks.CAPACITY;i++) { scheduler.execute(()->executed[0]++); }
        var rejected=scheduler.execute(()->executed[0]++);
        assertInstanceOf(RejectedExecutionException.class,assertThrows(CompletionException.class,rejected::join).getCause());
        tasks.drain(); assertEquals(ClientTasks.CAPACITY-1,executed[0]);
        var accepted=scheduler.submit(()->42); tasks.drain(); assertEquals(42,accepted.join());
    }
    @Test void concurrentProducersPreserveEverySubmissionAndOwnerOnlyDrain() throws Exception {
        ClientTasks tasks=new ClientTasks(); var scheduler=tasks.scoped(null);
        java.util.concurrent.atomic.AtomicInteger executed=new java.util.concurrent.atomic.AtomicInteger();
        List<Thread> workers=new ArrayList<>(); AtomicReference<Throwable> failure=new AtomicReference<>();
        for(int producer=0;producer<4;producer++) {
            workers.add(new Thread(()->{
                for(int i=0;i<100;i++) { scheduler.execute(executed::incrementAndGet); }
                try { tasks.drain(); } catch(IllegalStateException expected) { failure.set(expected); }
            }));
        }
        for(Thread worker:workers) { worker.start(); }
        for(Thread worker:workers) { worker.join(); }
        assertInstanceOf(IllegalStateException.class,failure.get()); assertEquals(0,executed.get());
        tasks.drain(); assertEquals(400,executed.get());
    }
}
