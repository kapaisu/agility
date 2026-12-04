package dev.agility.bridge.server;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;

final class GameCompat {
    private GameCompat() {}

    static boolean allowed(CommandSourceStack source, int level) {
        return level == 0 || source.hasPermission(level);
    }

    static ServerPlayer player(PlayerList players, String name) { return players.getPlayerByName(name); }

    static String dimension(ServerPlayer player) { return player.level().dimension().location().toString(); }
}
