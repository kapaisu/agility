package dev.agility.api.event;

@FunctionalInterface
public interface PacketCallback {
    /** True cancels handling/sending and stops later listeners. Runs on the packet method's thread. */
    boolean onPacket(PacketEvent event) throws Exception;
}
