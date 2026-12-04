package dev.agility.loader;

import dev.agility.api.Environment;
import dev.agility.api.transform.MethodTarget;
import java.util.List;

interface GameAdapter {
    String version();
    Environment environment();
    List<String> targets();
    String entryClass();
    byte[] transform(byte[] original);
    boolean hasAlias(String alias);
    MethodTarget method(String alias);
}
