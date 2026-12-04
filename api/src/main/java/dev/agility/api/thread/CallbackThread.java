package dev.agility.api.thread;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Describes callback execution, not the thread on which its registration method may be called. */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD, ElementType.TYPE})
public @interface CallbackThread {
    Domain value();
    enum Domain { CLIENT, RENDER, PACKET_METHOD, TARGET_METHOD, STARTUP, SERVER }
}
