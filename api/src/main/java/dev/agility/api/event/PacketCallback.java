package dev.agility.api.event;

@FunctionalInterface
public interface PacketCallback {
    boolean onPacket(PacketEvent event) throws Exception;
}
