package dev.agility.loader;

import dev.agility.api.ui.Canvas;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ClientApiTest {
    @Test void callbackClassLoaderContextIsRestoredAfterSuccessAndFailure() {
        Thread thread = Thread.currentThread();
        ClassLoader original = thread.getContextClassLoader();
        ClassLoader scope = new ClassLoader(original) {};
        Engine engine = new Engine(0);
        var context = engine.context("test", scope);
        context.everyTicks("success", 1, tick -> assertSame(scope, thread.getContextClassLoader()));
        context.everyTicks("failure", 1, tick -> {
            assertSame(scope, thread.getContextClassLoader());
            throw new IllegalStateException("expected callback failure");
        });
        engine.tick();
        assertSame(original, thread.getContextClassLoader());
    }
    @Test void worldEventsAreChangeDrivenCancellableAndProfiled() {
        boolean[] present = {false};
        dev.agility.api.ClientAccess client = new dev.agility.api.ClientAccess() {
            @Override public int fps() { return 60; }
            @Override public boolean inWorld() { return present[0]; }
            @Override public boolean screenOpen() { return false; }
            @Override public boolean isCurrentScreen(dev.agility.api.ui.ClientScreen screen) { return false; }
            @Override public boolean keyDown(int key) { return false; }
            @Override public boolean mouseDown(int button) { return false; }
            @Override public void openScreen(dev.agility.api.ui.ClientScreen screen) {}
            @Override public void closeScreen() {}
        };
        var info = new dev.agility.api.ModInfo("test", "1.0.0");
        Engine engine = new Engine(1, client, java.nio.file.Path.of("config"), List.of(info));
        var context = engine.context("test");
        List<Boolean> changes = new ArrayList<>();
        var subscription = context.onWorldChange("world", changes::add);
        engine.tick(); engine.tick();
        assertTrue(changes.isEmpty());
        present[0] = true; engine.tick(); engine.tick();
        present[0] = false; engine.tick(); engine.tick();
        assertEquals(List.of(true, false), changes);
        subscription.close(); present[0] = true; engine.tick();
        assertEquals(2, changes.size());
        assertEquals(List.of(info), context.mods());
        assertThrows(UnsupportedOperationException.class, () -> context.mods().clear());
        assertTrue(engine.report().contains("\"kind\": \"world\""));
    }
    @Test void keyboardEventsAreConsumedInRegistrationOrder() {
        Engine engine = new Engine(1);
        var context = engine.context("test");
        List<Integer> calls = new ArrayList<>();
        context.onKey("first", (key, scan, action, modifiers) -> { calls.add(key); return key == 344; });
        context.onKey("second", (key, scan, action, modifiers) -> { calls.add(-key); return false; });
        assertTrue(engine.key(344, 0, 1, 0));
        assertEquals(List.of(344), calls);
        calls.clear();
        assertFalse(engine.key(65, 0, 1, 0));
        assertEquals(List.of(65, -65), calls);
    }

    @Test void cancelledHudAndKeyCallbacksAreNotInvoked() {
        Engine engine = new Engine(0);
        var context = engine.context("test");
        int[] calls = new int[1];
        var hud = context.onHud("hud", canvas -> calls[0]++);
        var key = context.onKey("key", (code, scan, action, modifiers) -> { calls[0]++; return true; });
        engine.hud(null);
        assertTrue(engine.key(344, 0, 1, 0));
        hud.close(); key.close();
        engine.hud(null);
        assertFalse(engine.key(344, 0, 1, 0));
        assertEquals(2, calls[0]);
        assertTrue(engine.report().contains("\"kind\": \"hud\""));
    }

    @Test void titleBrandingPreservesVanillaSuffixesAndIsIdempotent() {
        assertEquals("Minecraft 1.21.11/Agility", Branding.versionLabel("Minecraft 1.21.11"));
        assertEquals("Minecraft 1.21.11/Agility Demo", Branding.versionLabel("Minecraft 1.21.11 Demo"));
        assertEquals("Minecraft 1.21.11/Agility", Branding.versionLabel("Minecraft 1.21.11/Agility"));
        assertEquals("Copyright Mojang", Branding.versionLabel("Copyright Mojang"));
        assertEquals("Minecraft 1.21.110", Branding.versionLabel("Minecraft 1.21.110"));
    }
}
