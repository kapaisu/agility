package dev.agility.api.transform;

@FunctionalInterface
public interface RedirectCallback {
    /** Replaces the instruction's result. Return null for void calls/field writes. */
    Object redirect(RedirectContext context) throws Exception;
}
