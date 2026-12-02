package dev.agility.api.transform;

@FunctionalInterface
public interface InjectionCallback {
    void inject(InjectionContext context) throws Exception;
}
