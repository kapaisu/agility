package dev.agility.api;

import dev.agility.api.ui.HudCallback;
import dev.agility.api.thread.CallbackThread;
import java.nio.file.Path;
import java.util.List;
import dev.agility.api.event.EventCallback;
import dev.agility.api.event.PacketCallback;
import dev.agility.api.event.WorldRenderEvent;
import dev.agility.api.event.EntityRenderEvent;

public interface ModContext {
    String modId();

    default Environment environment() { return Environment.CLIENT; }

    @CallbackThread(CallbackThread.Domain.CLIENT)
    Subscription everyTicks(String name, int intervalTicks, TickCallback callback);

    @CallbackThread(CallbackThread.Domain.CLIENT)
    Subscription afterFrame(String name, Runnable callback);

    @CallbackThread(CallbackThread.Domain.RENDER)
    Subscription onHud(String name, HudCallback callback);
    @CallbackThread(CallbackThread.Domain.CLIENT)
    Subscription onKey(String name, KeyCallback callback);
    ClientAccess client();
    default dev.agility.api.thread.ClientScheduler clientScheduler() {
        throw new UnsupportedOperationException("Client scheduling is unavailable in this host");
    }
    Path configDirectory();

    default Config config() { return Config.open(configDirectory().resolve("settings.properties")); }

    default List<ModInfo> mods() { return List.of(); }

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
