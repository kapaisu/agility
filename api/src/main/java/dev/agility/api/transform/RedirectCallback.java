package dev.agility.api.transform;

@FunctionalInterface
public interface RedirectCallback {
    Object redirect(RedirectContext context) throws Exception;
}
