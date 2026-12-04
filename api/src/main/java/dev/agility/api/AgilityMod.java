package dev.agility.api;

/** An Agility mod. Initialization runs on the game thread before game callbacks: after the first client tick, or at the first server tick. */
@dev.agility.api.thread.CallbackThread(dev.agility.api.thread.CallbackThread.Domain.CLIENT)
public interface AgilityMod {
    void onInitialize(ModContext context) throws Exception;
}
