package dev.agility.loader;

/** Title screen branding is loader behavior, independent of installed mods. */
public final class Branding {
    private Branding() {}

    public static String versionLabel(String original) {
        String version = "Minecraft " + GameEnvironment.version();
        return (original.equals(version) || original.startsWith(version + " "))
                ? version + "/Agility" + original.substring(version.length()) : original;
    }
}
