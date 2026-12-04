package dev.agility.bridge;

import com.mojang.blaze3d.platform.InputConstants;

final class KeyCodes {
    private static final int[] GLFW = {
            32, 39, 44, 45, 46, 47, 48, 49, 50, 51, 52, 53, 54, 55, 56, 57, 59, 61, 65, 66, 67, 68, 69, 70, 71, 72, 73,
            74, 75, 76, 77, 78, 79, 80, 81, 82, 83, 84, 85, 86, 87, 88, 89, 90, 91, 92, 93, 96, 256, 257, 258, 259, 260,
            261, 262, 263, 264, 265, 266, 267, 268, 269, 280, 281, 282, 283, 284, 290, 291, 292, 293, 294, 295, 296,
            297, 298, 299, 300, 301, 302, 303, 304, 305, 306, 307, 308, 309, 310, 311, 312, 313, 320, 321, 322, 323,
            324, 325, 326, 327, 328, 329, 330, 332, 334, 335, 336, 340, 341, 342, 343, 344, 345, 346, 347
    };
    private static final int[] SDL = {
            44, 52, 54, 45, 55, 56, 39, 30, 31, 32, 33, 34, 35, 36, 37, 38, 51, 46, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13,
            14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 47, 49, 48, 53, 41, 40, 43, 42, 73, 76, 79,
            80, 81, 82, 75, 78, 74, 77, 57, 71, 83, 70, 72, 58, 59, 60, 61, 62, 63, 64, 65, 66, 67, 68, 69, 104, 105,
            106, 107, 108, 109, 110, 111, 112, 113, 114, 115, 98, 89, 90, 91, 92, 93, 94, 95, 96, 97, 220, 85, 87, 88,
            103, 225, 224, 226, 227, 229, 228, 230, 231
    };
    private static final int[] TO_SDL = new int[348];
    private static final int[] TO_GLFW = new int[232];
    private static final int[] MOUSE_TO_SDL = {1, 3, 2, 4, 5, 6, 7, 8};

    static {
        java.util.Arrays.fill(TO_SDL, -1);
        java.util.Arrays.fill(TO_GLFW, -1);
        for (int index = 0; index < GLFW.length; index++) {
            TO_SDL[GLFW[index]] = SDL[index];
            TO_GLFW[SDL[index]] = GLFW[index];
        }
    }

    private KeyCodes() {}

    static int toSdl(int glfw) { return glfw >= 0 && glfw < TO_SDL.length ? TO_SDL[glfw] : -1; }
    static int toGlfw(int sdl) { return sdl >= 0 && sdl < TO_GLFW.length ? TO_GLFW[sdl] : -1; }
    static int action(int sdl) { return sdl == InputConstants.REPEAT ? 2 : sdl; }

    static int modifiers(int sdl) {
        return ((sdl & InputConstants.MOD_SHIFT) != 0 ? 1 : 0) | ((sdl & InputConstants.MOD_CONTROL) != 0 ? 2 : 0)
                | ((sdl & InputConstants.MOD_ALT) != 0 ? 4 : 0) | ((sdl & InputConstants.MOD_SUPER) != 0 ? 8 : 0)
                | ((sdl & InputConstants.MOD_CAPS_LOCK) != 0 ? 16 : 0) | ((sdl & InputConstants.MOD_NUM_LOCK) != 0 ? 32 : 0);
    }

    static int mouseToSdl(int glfw) { return glfw >= 0 && glfw < MOUSE_TO_SDL.length ? MOUSE_TO_SDL[glfw] : -1; }
}
