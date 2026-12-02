package dev.agility.api.event;

@FunctionalInterface
public interface EventCallback<T> { void onEvent(T event) throws Exception; }
