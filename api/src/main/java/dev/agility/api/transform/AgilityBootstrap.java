package dev.agility.api.transform;

/** Optional descriptor bootstrap entrypoint. Loaded before Minecraft starts; register hooks only. */
@dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.STARTUP)
public interface AgilityBootstrap {
    void onBootstrap(BootstrapContext context) throws Exception;
}
