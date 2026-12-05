package dev.agility.api;

@dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.CLIENT)
public interface AgilityMod {
    void onInitialize(ModContext context) throws Exception;
}
