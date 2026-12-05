package dev.agility.api.transform;

@FunctionalInterface
public interface ValueModifier {
    Object modify(Object original) throws Exception;
}
