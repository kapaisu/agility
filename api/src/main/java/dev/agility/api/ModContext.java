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
 * Register callbacks on the game thread: the client thread, or the server thread on a dedicated server.
 * Execution affinity is annotated per callback. Callback names must be unique within a mod.
 * Register work only as frequently as necessary; gameplay work is never automatically throttled.
 */
public interface ModContext {
    String modId();

    default Environment environment() { return Environment.CLIENT; }

    /** First runs after intervalTicks game ticks, then once per interval. No catch-up bursts. */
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

    default ServerAccess server() {
        throw new UnsupportedOperationException("Server access is only available on a dedicated server");
    }
    default dev.agility.api.thread.ServerScheduler serverScheduler() {
        throw new UnsupportedOperationException("Server scheduling is only available on a dedicated server");
    }
    @CallbackThread(CallbackThread.Domain.SERVER)
    default Subscription onPlayerJoin(String name, PlayerCallback callback) {
        throw new UnsupportedOperationException("Player events are only available on a dedicated server");
    }
    @CallbackThread(CallbackThread.Domain.SERVER)
    default Subscription onPlayerLeave(String name, PlayerCallback callback) {
        throw new UnsupportedOperationException("Player events are only available on a dedicated server");
    }
    @CallbackThread(CallbackThread.Domain.SERVER)
    default Subscription onServerStopping(String name, Runnable callback) {
        throw new UnsupportedOperationException("Server lifecycle events are only available on a dedicated server");
    }
    @CallbackThread(CallbackThread.Domain.SERVER)
    default Subscription registerCommand(String name, int permissionLevel, CommandCallback callback) {
        throw new UnsupportedOperationException("Commands are only available on a dedicated server");
    }
    @CallbackThread(CallbackThread.Domain.SERVER)
    default Subscription registerCommand(String name, CommandCallback callback) {
        return registerCommand(name, 0, callback);
    }
}
