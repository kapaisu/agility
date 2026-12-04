package dev.agility.bridge;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

final class GameCompat {
    private GameCompat() {}

    static Item item(String id) { return BuiltInRegistries.ITEM.getValue(Identifier.parse(id)); }

    static long window() { return Minecraft.getInstance().getWindow().handle(); }
}
