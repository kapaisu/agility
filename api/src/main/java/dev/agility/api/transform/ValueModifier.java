package dev.agility.api.transform;

/** Primitive values use their exact boxed type; reference replacements must be assignable. */
@FunctionalInterface
public interface ValueModifier {
    Object modify(Object original) throws Exception;
}
