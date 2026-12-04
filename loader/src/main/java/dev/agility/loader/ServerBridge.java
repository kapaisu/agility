package dev.agility.loader;

import dev.agility.api.PlayerView;
import dev.agility.api.ServerAccess;
import java.util.List;

public interface ServerBridge extends ServerAccess {
    PlayerView view(Object player);
    void install(ServerCommand command);
    void installAll(Object commands, List<ServerCommand> registered);
}
