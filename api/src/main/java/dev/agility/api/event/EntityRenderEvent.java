package dev.agility.api.event;

/** Before an entity render state is submitted. This is a render-state object, not a live Entity. */
public record EntityRenderEvent(Object renderState, Object cameraState, double x, double y, double z,
                                Object poseStack, Object collector) {}
