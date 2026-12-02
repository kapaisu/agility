package dev.agility.loader;

import dev.agility.api.ClientAccess;
import dev.agility.api.ModContext;
import dev.agility.api.event.PacketCallback;
import dev.agility.api.thread.CallbackThread;
import dev.agility.api.thread.ThreadConfined;
import dev.agility.api.thread.ThreadGuard;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ThreadContractTest {
    @Test void guardAllowsOwnerAndRejectsWorkerWithoutMovingWork() throws Exception {
        ThreadGuard guard = new ThreadGuard("Client operation");
        assertTrue(guard.isOwnerThread()); guard.check();
        AtomicReference<Throwable> result = new AtomicReference<>();
        Thread worker = new Thread(() -> {
            assertFalse(guard.isOwnerThread());
            try { guard.check(); } catch (Throwable failure) { result.set(failure); }
        }, "network-test");
        worker.start(); worker.join();
        assertInstanceOf(IllegalStateException.class, result.get());
        assertTrue(result.get().getMessage().contains("network-test"));
    }

    @Test void publicApiExposesCallbackAffinityForTooling() throws Exception {
        assertEquals(CallbackThread.Domain.CLIENT, ClientAccess.class.getAnnotation(ThreadConfined.class).value());
        assertEquals(CallbackThread.Domain.PACKET_METHOD, ModContext.class.getMethod("onPacket", String.class, PacketCallback.class)
                .getAnnotation(CallbackThread.class).value());
        assertEquals(CallbackThread.Domain.RENDER, ModContext.class.getMethod("onWorldRender", String.class,
                dev.agility.api.event.EventCallback.class).getAnnotation(CallbackThread.class).value());
    }
}
