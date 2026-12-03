package dev.agility.loader;

import dev.agility.api.Keys;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class InputCodesTest {
    @Test void sdlKeysPreserveThePublicKeyContract() {
        assertEquals(26, InputCodes.toSdl(Keys.W));
        assertEquals(Keys.W, InputCodes.toApi(26));
        assertEquals(229, InputCodes.toSdl(Keys.RIGHT_SHIFT));
        assertEquals(Keys.RIGHT_SHIFT, InputCodes.toApi(229));
        assertEquals(41, InputCodes.toSdl(Keys.ESCAPE));
        for (int key = 0; key < 349; key++) {
            int nativeKey = InputCodes.toSdl(key);
            if (nativeKey >= 0) { assertEquals(key, InputCodes.toApi(nativeKey)); }
        }
        assertEquals(-1, InputCodes.toSdl(-1));
        assertEquals(-1, InputCodes.toApi(512));
    }
    @Test void mouseButtonsRepeatAndModifierMasksKeepApiValues() {
        for (int button = 0; button < 8; button++) {
            assertEquals(button, InputCodes.mouseToApi(InputCodes.mouseToSdl(button)));
        }
        assertEquals(3, InputCodes.mouseToSdl(1));
        assertEquals(-1, InputCodes.mouseToSdl(8));
        assertEquals(Keys.REPEAT, InputCodes.action(-1));
        assertEquals(Keys.PRESS, InputCodes.action(1));
        assertEquals(63, InputCodes.modifiers(3 | 192 | 768 | 3072 | 8192 | 4096));
        assertEquals(0, InputCodes.modifiers(32768));
    }
}
