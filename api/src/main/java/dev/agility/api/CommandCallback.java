package dev.agility.api;

@FunctionalInterface
public interface CommandCallback {
    void run(CommandSource source, String arguments) throws Exception;
}
