package dev.agility.api;

import java.util.Optional;
import java.util.UUID;

@dev.agility.api.thread.ThreadConfined(dev.agility.api.thread.CallbackThread.Domain.SERVER)
public interface CommandSource {
    String name();
    Optional<UUID> player();
    boolean hasPermission(int level);
    void reply(String message);
    void fail(String message);
}
