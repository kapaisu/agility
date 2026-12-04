package dev.agility.example.server;

import dev.agility.api.AgilityMod;
import dev.agility.api.ModContext;
import dev.agility.api.ModInfo;
import dev.agility.api.ServerAccess;
import dev.agility.api.transform.AgilityBootstrap;
import dev.agility.api.transform.BootstrapContext;
import dev.agility.api.transform.HookPoint;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

public final class ServerExample implements AgilityMod, AgilityBootstrap {
    private static long hookedTicks;
    private final AtomicLong packets = new AtomicLong();

    @Override public void onBootstrap(BootstrapContext context) {
        context.hook("count-ticks", context.resolveMethod("server.tick"), HookPoint.HEAD, () -> hookedTicks++);
    }

    @Override public void onInitialize(ModContext context) {
        ServerAccess server = context.server();
        System.out.println("[Agility Server Example] Loaded on " + Thread.currentThread().getName());
        context.everyTicks("report", 200, tick -> {
            if (tick == 200) {
                System.out.println("[Agility Server Example] Tick " + tick + ", hook saw " + hookedTicks + " ticks, "
                        + String.format(Locale.ROOT, "%.2f", server.averageTickMillis()) + " ms per tick");
            }
        });
        context.onPlayerJoin("greet", player -> {
            server.message(player.id(), "Welcome, " + player.name() + ". Try /agility");
            System.out.println("[Agility Server Example] " + player.name() + " joined in " + player.dimension());
        });
        context.onPacket("count-packets", event -> {
            packets.incrementAndGet();
            return false;
        });
        context.onPlayerLeave("farewell", player -> System.out.println("[Agility Server Example] " + player.name() + " left"));
        context.registerCommand("agility", (source, arguments) -> {
            String mods = context.mods().stream().map(ModInfo::id).collect(Collectors.joining(", "));
            source.reply("Agility mods: " + mods);
            source.reply(String.format(Locale.ROOT, "%d/%d players | %.2f ms per tick | %d packets",
                    server.playerCount(), server.maxPlayers(), server.averageTickMillis(), packets.get()));
            if (!arguments.isBlank()) { source.reply("Arguments: " + arguments); }
        });
        context.onServerStopping("goodbye", () -> System.out.println("[Agility Server Example] Server stopping"));
    }
}
