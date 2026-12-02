package dev.agility.loader;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

record Dependency(String id, String constraint, VersionRange range) {
    static List<Dependency> parse(String value) throws IOException {
        if (value.isBlank()) { return List.of(); }
        List<Dependency> result = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (String item : value.split(",", -1)) {
            String[] parts = item.trim().split("@", -1);
            ModDescriptor.checkId(parts[0]);
            if (parts.length > 2 || !ids.add(parts[0])) {
                throw new IOException("Malformed or duplicate dependency: " + item);
            }
            String constraint = parts.length == 1 ? "*" : parts[1].trim();
            try { result.add(new Dependency(parts[0], constraint, VersionRange.parse(constraint))); }
            catch (IllegalArgumentException exception) { throw new IOException("Invalid dependency " + item, exception); }
        }
        return List.copyOf(result);
    }

    @Override public String toString() { return id + "@" + constraint; }
}
