package dev.agility.bridge.server;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.players.PlayerList;

final class GameCompat {
    private GameCompat() {}

    static boolean allowed(CommandSourceStack source, int level) {
        return level == 0 || source.permissions().hasPermission(new Permission.HasCommandLevel(PermissionLevel.byId(level)));
    }

    static ServerPlayer player(PlayerList players, String name) { return players.getPlayer(name); }

    static String dimension(ServerPlayer player) { return player.level().dimension().identifier().toString(); }
}
