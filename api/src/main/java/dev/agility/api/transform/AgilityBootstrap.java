package dev.agility.api.transform;

@dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.STARTUP)
public interface AgilityBootstrap {
    void onBootstrap(BootstrapContext context) throws Exception;
}
