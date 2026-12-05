package dev.agility.api.event;

public record PacketEvent(Object connection, Object packet, boolean outbound) {}
