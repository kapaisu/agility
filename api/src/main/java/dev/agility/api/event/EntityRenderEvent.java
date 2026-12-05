package dev.agility.api.event;

public record EntityRenderEvent(Object renderState, Object cameraState, double x, double y, double z,
                                Object poseStack, Object collector) {}
