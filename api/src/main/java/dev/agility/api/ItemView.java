package dev.agility.api;

import java.util.Objects;

public record ItemView(String id, String name, int count, int damage, int maxDamage) {
    public static final ItemView EMPTY = new ItemView("minecraft:air", "", 0, 0, 0);

    public ItemView {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        if (count < 0 || damage < 0 || maxDamage < 0) { throw new IllegalArgumentException("Negative item values"); }
    }

    public boolean empty() { return count == 0 || id.equals("minecraft:air"); }
    public int remaining() { return Math.max(0, maxDamage - damage); }
    public int durabilityPercent() { return maxDamage == 0 ? -1 : (int) Math.min(100, Math.round(remaining() * 100.0 / maxDamage)); }
}
