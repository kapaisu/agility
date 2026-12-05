package dev.agility.loader;

import dev.agility.api.Config;
import dev.agility.api.ui.Animation;
import dev.agility.api.ui.Colors;
import dev.agility.api.ui.Easing;
import dev.agility.api.ui.Spring;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class UiToolkitTest {
    @TempDir Path directory;

    @Test void configRoundTripsTypedValuesAndOnlyWritesWhenChanged() throws Exception {
        Path file = directory.resolve("mod/settings.properties");
        Config config = Config.open(file);
        assertEquals(7, config.integer("missing", 7));
        config.set("name", " spaced = value # with: symbols\n").set("on", true).set("count", 42).set("ratio", 0.25).set("unicode", "café");
        config.save();
        Properties raw = new Properties();
        try (var reader = Files.newBufferedReader(file)) { raw.load(reader); }
        assertEquals(" spaced = value # with: symbols\n", raw.getProperty("name"));
        Config loaded = Config.open(file);
        assertEquals(" spaced = value # with: symbols\n", loaded.string("name", ""));
        assertTrue(loaded.flag("on", false));
        assertEquals(42, loaded.integer("count", 0));
        assertEquals(0.25, loaded.number("ratio", 0));
        assertEquals("café", loaded.string("unicode", ""));
        assertFalse(loaded.dirty());
        long modified = Files.getLastModifiedTime(file).toMillis();
        loaded.set("count", 42);
        assertFalse(loaded.dirty());
        loaded.save();
        assertEquals(modified, Files.getLastModifiedTime(file).toMillis());
        loaded.set("count", "not a number").set("on", "maybe");
        assertEquals(5, loaded.integer("count", 5));
        assertEquals(3, loaded.integer("count", 9, 0, 3));
        assertTrue(loaded.flag("on", true));
        assertEquals(List.of("count", "name", "on", "ratio", "unicode"), List.copyOf(loaded.keys()).stream().sorted().toList());
        assertThrows(IllegalArgumentException.class, () -> loaded.set("", "x"));
    }

    @Test void modContextSharesOneConfigPerModAndSavesItOnShutdown() throws Exception {
        Engine engine = new Engine(0, (dev.agility.api.ClientAccess) null, directory, List.of());
        Config first = engine.context("one").config();
        assertSame(first, engine.context("one").config());
        assertNotSame(first, engine.context("two").config());
        first.set("opened", 3);
        engine.saveConfigs();
        assertEquals(3, Config.open(directory.resolve("one/settings.properties")).integer("opened", 0));
    }

    @Test void easingsStartAtZeroEndAtOneAndCubicBezierMatchesKnownCurves() {
        for (Easing easing : List.of(Easing.LINEAR, Easing.OUT_QUAD, Easing.OUT_CUBIC, Easing.OUT_QUINT, Easing.OUT_EXPO, Easing.IN_OUT_CUBIC, Easing.OUT_BACK)) {
            assertEquals(0, easing.apply(0), 1e-6);
            assertEquals(1, easing.apply(1), 1e-6);
        }
        Easing linear = Easing.cubicBezier(0.25f, 0.25f, 0.75f, 0.75f);
        for (float t = 0; t <= 1; t += 0.1f) { assertEquals(t, linear.apply(t), 1e-3); }
        Easing ease = Easing.cubicBezier(0.25f, 0.1f, 0.25f, 1f);
        assertEquals(0.8024f, ease.apply(0.5f), 2e-3);
        float previous = 0;
        for (float t = 0; t <= 1; t += 0.01f) {
            float value = ease.apply(t);
            assertTrue(value >= previous - 1e-5);
            previous = value;
        }
        assertThrows(IllegalArgumentException.class, () -> Easing.cubicBezier(-0.1f, 0, 1, 1));
    }

    @Test void colorsMixPerChannelAndScaleAlpha() {
        assertEquals(0xff808080, Colors.mix(0xff000000, 0xffffffff, 0.5f));
        assertEquals(0x80ff0000, Colors.mix(0x00ff0000, 0xffff0000, 0.5f));
        assertEquals(0xff123456, Colors.mix(0xff123456, 0, -1));
        assertEquals(0x80123456, Colors.withAlpha(0xff123456, 128 / 255f));
        assertEquals(0x40123456, Colors.fade(0x80123456, 0.5f));
        assertEquals(0x7f010203, Colors.argb(0x7f, 1, 2, 3));
        assertEquals(0x7f, Colors.alpha(0x7f010203));
    }

    @Test void animationRetargetsOnlyWhenTheTargetChanges() throws Exception {
        Animation animation = new Animation(0).duration(40).easing(Easing.LINEAR);
        assertEquals(0, animation.value());
        animation.to(1);
        assertTrue(animation.running());
        Thread.sleep(15);
        float mid = animation.to(1).value();
        assertTrue(mid > 0 && mid < 1, "value " + mid);
        Thread.sleep(40);
        assertEquals(1, animation.value());
        assertFalse(animation.running());
        assertEquals(0.5f, animation.snap(0.5f).value());
        assertEquals(2, new Animation(0).duration(0).to(2).value());
    }

    @Test void springSettlesOnItsTarget() throws Exception {
        Spring spring = new Spring(0);
        spring.value();
        spring.to(10);
        long deadline = System.nanoTime() + 3_000_000_000L;
        while (!spring.settled() && System.nanoTime() < deadline) {
            spring.value();
            Thread.sleep(5);
        }
        assertTrue(spring.settled());
        assertEquals(10, spring.value());
        assertEquals(3, spring.snap(3).value());
        assertThrows(IllegalArgumentException.class, () -> spring.stiffness(0));
    }
}
