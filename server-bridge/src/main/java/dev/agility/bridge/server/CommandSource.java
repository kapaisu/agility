package dev.agility.bridge.server;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

final class CommandSource implements dev.agility.api.CommandSource {
    private final CommandSourceStack source;

    CommandSource(CommandSourceStack source) { this.source = source; }

    @Override public String name() { return source.getTextName(); }
    @Override public Optional<UUID> player() { return Optional.ofNullable(source.getPlayer()).map(ServerPlayer::getUUID); }
    @Override public boolean hasPermission(int level) { return GameCompat.allowed(source, level); }
    @Override public void reply(String message) { source.sendSuccess(() -> Component.literal(message), false); }
    @Override public void fail(String message) { source.sendFailure(Component.literal(message)); }
}
