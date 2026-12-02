package dev.agility.api.transform;

public enum HookPoint {
    /** Before the method body. */
    HEAD,
    /** Before every normal return, preserving any return value. Does not run on an exception. */
    RETURN
}
