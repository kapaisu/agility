package dev.agility.api.event;

/** Native game objects are opaque unless compiling/remapping against Minecraft. */
public record PacketEvent(Object connection, Object packet, boolean outbound) {}
