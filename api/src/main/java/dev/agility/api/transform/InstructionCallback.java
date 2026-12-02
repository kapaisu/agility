package dev.agility.api.transform;

@FunctionalInterface
public interface InstructionCallback {
    void at(InstructionContext context) throws Exception;
}
