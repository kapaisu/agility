package dev.agility.api.event;

/** Before LevelRenderer.renderLevel builds/executes the frame. Client render thread only. */
public record WorldRenderEvent(Object renderer, Object camera) {}
