package example;

import dev.agility.api.AgilityMod;
import dev.agility.api.ModContext;
import java.nio.file.Files;
import java.nio.file.Path;

/** Standalone mod project: demonstrate sparse updates and an explicit background/client handoff. */
public final class HelloAgility implements AgilityMod {
    private volatile String message = "Hello from Agility";
    @Override public void onInitialize(ModContext context) {
        var scheduler = context.clientScheduler();
        Path file = context.configDirectory().resolve("message.txt");
        Thread.startVirtualThread(() -> {
            try {
                String loaded = Files.isRegularFile(file) ? Files.readString(file).strip() : "Hello from Agility";
                scheduler.execute(() -> message = loaded).exceptionally(failure -> {
                    System.err.println("[Hello Agility] Client handoff failed: " + failure); return null;
                });
            } catch (java.io.IOException failure) {
                System.err.println("[Hello Agility] Cannot read configuration: " + failure.getMessage());
            }
        });
        context.everyTicks("status", 200, tick ->
                System.out.println("[Hello Agility] " + message + " | FPS " + context.client().fps()));
    }
}
