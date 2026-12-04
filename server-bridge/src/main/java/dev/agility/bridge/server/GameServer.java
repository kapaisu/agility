package dev.agility.bridge.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.agility.api.PlayerView;
import dev.agility.loader.ServerBridge;
import dev.agility.loader.ServerCommand;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class GameServer implements ServerBridge {
    private final MinecraftServer server;

    public GameServer(Object server) { this.server = (MinecraftServer) server; checkThread(); }

    private void checkThread() {
        if (!server.isSameThread()) { throw new IllegalStateException("Minecraft server access requires the server thread"); }
    }

    @Override public long tickCount() { checkThread(); return server.getTickCount(); }
    @Override public double averageTickMillis() { checkThread(); return server.getAverageTickTimeNanos() / 1_000_000.0; }
    @Override public int playerCount() { checkThread(); return server.getPlayerList().getPlayerCount(); }
    @Override public int maxPlayers() { checkThread(); return server.getPlayerList().getMaxPlayers(); }
    @Override public String motd() { checkThread(); return server.getMotd(); }

    @Override public List<PlayerView> players() {
        checkThread();
        return server.getPlayerList().getPlayers().stream().map(GameServer::snapshot).toList();
    }

    @Override public Optional<PlayerView> player(UUID id) {
        checkThread();
        return Optional.ofNullable(server.getPlayerList().getPlayer(id)).map(GameServer::snapshot);
    }

    @Override public Optional<PlayerView> player(String name) {
        checkThread();
        return Optional.ofNullable(GameCompat.player(server.getPlayerList(), name)).map(GameServer::snapshot);
    }

    @Override public void broadcast(String message) {
        checkThread();
        server.getPlayerList().broadcastSystemMessage(Component.literal(message), false);
    }

    @Override public boolean message(UUID id, String message) {
        checkThread();
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        if (player == null) { return false; }
        player.sendSystemMessage(Component.literal(message));
        return true;
    }

    @Override public boolean kick(UUID id, String reason) {
        checkThread();
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        if (player == null) { return false; }
        player.connection.disconnect(Component.literal(reason));
        return true;
    }

    @Override public void runCommand(String command) {
        checkThread();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
    }

    @Override public PlayerView view(Object player) { return snapshot((ServerPlayer) player); }

    @Override public void install(ServerCommand command) {
        checkThread();
        register(server.getCommands().getDispatcher(), command);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) { server.getCommands().sendCommands(player); }
    }

    @Override public void installAll(Object commands, List<ServerCommand> registered) {
        CommandDispatcher<CommandSourceStack> dispatcher = ((Commands) commands).getDispatcher();
        for (ServerCommand command : registered) {
            if (!command.enabled()) { continue; }
            try { register(dispatcher, command); }
            catch (IllegalArgumentException conflict) { System.err.println("[Agility] " + conflict.getMessage()); }
        }
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher, ServerCommand command) {
        if (dispatcher.getRoot().getChild(command.name()) != null) {
            throw new IllegalArgumentException("/" + command.name() + " from " + command.modId() + " conflicts with an existing command");
        }
        dispatcher.register(Commands.literal(command.name())
                .requires(source -> GameCompat.allowed(source, command.permissionLevel()))
                .executes(context -> run(command, context, ""))
                .then(Commands.argument("arguments", StringArgumentType.greedyString())
                        .executes(context -> run(command, context, StringArgumentType.getString(context, "arguments")))));
    }

    private static int run(ServerCommand command, CommandContext<CommandSourceStack> context, String arguments) {
        return command.execute(new CommandSource(context.getSource()), arguments) ? 1 : 0;
    }

    private static PlayerView snapshot(ServerPlayer player) {
        return new PlayerView(player.getUUID(), player.getScoreboardName(), GameCompat.dimension(player),
                player.getX(), player.getY(), player.getZ(), player.connection == null ? -1 : player.connection.latency());
    }
}
