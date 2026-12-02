package dev.agility.api;

import dev.agility.api.ui.HudCallback;
import dev.agility.api.thread.CallbackThread;
import java.nio.file.Path;
import java.util.List;
import dev.agility.api.event.EventCallback;
import dev.agility.api.event.PacketCallback;
import dev.agility.api.event.WorldRenderEvent;
import dev.agility.api.event.EntityRenderEvent;

/**
 * Register callbacks on the client thread; execution affinity is annotated per callback. Callback names must be unique within a mod.
 * Register work only as frequently as necessary; gameplay work is never automatically throttled.
 */
public interface ModContext {
    String modId();

    /** First runs after intervalTicks ticks, then once per interval. No catch-up bursts. */
    @CallbackThread(CallbackThread.Domain.CLIENT)
    Subscription everyTicks(String name, int intervalTicks, TickCallback callback);

    /** Runs after Minecraft's frame method returns. This is not an in-world drawing hook. */
    @CallbackThread(CallbackThread.Domain.CLIENT)
    Subscription afterFrame(String name, Runnable callback);

    /** Custom HUD extraction, keyboard input and screen access through Agility's own UI API. */
    @CallbackThread(CallbackThread.Domain.RENDER)
    Subscription onHud(String name, HudCallback callback);
    @CallbackThread(CallbackThread.Domain.CLIENT)
    Subscription onKey(String name, KeyCallback callback);
    ClientAccess client();
    /** May be cached and called from packet/worker threads. Never block the client waiting on its futures. */
    default dev.agility.api.thread.ClientScheduler clientScheduler() {
        throw new UnsupportedOperationException("Client scheduling is unavailable in this host");
    }
    Path configDirectory();

    /** Immutable installed mod list in dependency order. */
    default List<ModInfo> mods() { return List.of(); }

    /** Fires only on a join/leave transition, not every tick. No initial menu event. */
    @CallbackThread(CallbackThread.Domain.CLIENT)
    default Subscription onWorldChange(String name, WorldCallback callback) {
        throw new UnsupportedOperationException("World events are unavailable in this host");
    }
    @CallbackThread(CallbackThread.Domain.PACKET_METHOD)
    default Subscription onPacket(String name, PacketCallback callback) {
        throw new UnsupportedOperationException("Packet events are unavailable in this host");
    }
    @CallbackThread(CallbackThread.Domain.RENDER)
    default Subscription onWorldRender(String name, EventCallback<WorldRenderEvent> callback) {
        throw new UnsupportedOperationException("World rendering events are unavailable in this host");
    }
    @CallbackThread(CallbackThread.Domain.RENDER)
    default Subscription onEntityRender(String name, EventCallback<EntityRenderEvent> callback) {
        throw new UnsupportedOperationException("Entity rendering events are unavailable in this host");
    }
}
