package dev.agility.loader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/** A startup snapshot, not a promise that every combination of mod behavior is compatible. */
final class CompatibilityReport {
    private CompatibilityReport() {}
    static void write(Path path, List<ModDescriptor> mods, HookRegistry hooks) throws IOException {
        StringBuilder json = new StringBuilder("{\n  \"schema\":1,\n  \"minecraft\":")
                .append(ProfileReport.quote(GameEnvironment.version())).append(",\n  \"mods\":[");
        for (int i = 0; i < mods.size(); i++) {
            if (i > 0) { json.append(','); }
            ModDescriptor mod = mods.get(i);
            json.append("{\"id\":").append(ProfileReport.quote(mod.id())).append(",\"version\":")
                    .append(ProfileReport.quote(mod.version())).append('}');
        }
        json.append("],\n  \"hooks\":").append(hooks.diagnostics()).append(",\n  \"warnings\":[");
        List<String> warnings = hooks.conflicts();
        for (int i = 0; i < warnings.size(); i++) {
            if (i > 0) { json.append(','); } json.append(ProfileReport.quote(warnings.get(i)));
        }
        json.append("]\n}\n");
        Path temporary = Files.createTempFile(path.toAbsolutePath().getParent(), "compatibility-", ".tmp");
        try {
            Files.writeString(temporary, json);
            try { Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (java.nio.file.AtomicMoveNotSupportedException exception) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally { Files.deleteIfExists(temporary); }
    }
}
