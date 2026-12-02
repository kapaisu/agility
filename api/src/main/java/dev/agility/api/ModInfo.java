package dev.agility.api;

/** Immutable metadata. Does not expose another mod's class loader or implementation. */
public record ModInfo(String id, String version) {}
