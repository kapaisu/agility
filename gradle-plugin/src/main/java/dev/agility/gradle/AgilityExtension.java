package dev.agility.gradle;

import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.Property;

public abstract class AgilityExtension {
    public abstract DirectoryProperty getHomeDirectory();
    public abstract Property<String> getJavaHome();
    public abstract Property<String> getPython();
    public abstract Property<String> getModId();
    public abstract Property<String> getEntrypoint();
    public abstract Property<String> getBootstrap();
    public abstract Property<String> getMinecraftVersion();
    public abstract Property<String> getDependencies();
    public abstract DirectoryProperty getRunDirectory();
    public abstract Property<Integer> getDebugPort();
    public abstract Property<Boolean> getDebugSuspend();
    public abstract Property<String> getEnvironment();
    public abstract Property<Boolean> getAcceptEula();
    public abstract DirectoryProperty getServerDirectory();
}
