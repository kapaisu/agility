package dev.agility.loader;

import dev.agility.api.CommandSource;

public interface ServerCommand {
    String name();
    String modId();
    int permissionLevel();
    boolean enabled();
    boolean execute(CommandSource source, String arguments);
}
