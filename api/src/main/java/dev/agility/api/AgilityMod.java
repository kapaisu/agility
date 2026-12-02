package dev.agility.api;

/** An Agility mod. Initialization runs on the client thread after its first completed tick. */
@dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.CLIENT)
public interface AgilityMod {
    void onInitialize(ModContext context) throws Exception;
}
