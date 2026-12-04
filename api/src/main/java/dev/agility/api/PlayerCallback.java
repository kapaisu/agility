package dev.agility.api;

@FunctionalInterface
public interface PlayerCallback {
    void onPlayer(PlayerView player) throws Exception;
}
