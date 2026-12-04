package dev.agility.api;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@dev.agility.api.thread.ThreadConfined(dev.agility.api.thread.CallbackThread.Domain.SERVER)
public interface ServerAccess {
    long tickCount();
    double averageTickMillis();
    int playerCount();
    int maxPlayers();
    String motd();
    List<PlayerView> players();
    Optional<PlayerView> player(UUID id);
    Optional<PlayerView> player(String name);
    void broadcast(String message);
    boolean message(UUID player, String message);
    boolean kick(UUID player, String reason);
    void runCommand(String command);
}
