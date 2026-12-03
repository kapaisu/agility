package dev.agility.loader;

import java.util.Arrays;

public final class InputCodes {
    private static final int[] TO_SDL = new int[349];
    private static final int[] TO_API = new int[512];
    static {
        Arrays.fill(TO_SDL, -1);
        Arrays.fill(TO_API, -1);
        int[][] pairs = {
            {32, 44},
            {39, 52},
            {44, 54},
            {45, 45},
            {46, 55},
            {47, 56},
            {48, 39},
            {49, 30},
            {50, 31},
            {51, 32},
            {52, 33},
            {53, 34},
            {54, 35},
            {55, 36},
            {56, 37},
            {57, 38},
            {59, 51},
            {61, 46},
            {65, 4},
            {66, 5},
            {67, 6},
            {68, 7},
            {69, 8},
            {70, 9},
            {71, 10},
            {72, 11},
            {73, 12},
            {74, 13},
            {75, 14},
            {76, 15},
            {77, 16},
            {78, 17},
            {79, 18},
            {80, 19},
            {81, 20},
            {82, 21},
            {83, 22},
            {84, 23},
            {85, 24},
            {86, 25},
            {87, 26},
            {88, 27},
            {89, 28},
            {90, 29},
            {91, 47},
            {92, 49},
            {93, 48},
            {96, 53},
            {256, 41},
            {257, 40},
            {258, 43},
            {259, 42},
            {260, 73},
            {261, 76},
            {262, 79},
            {263, 80},
            {264, 81},
            {265, 82},
            {266, 75},
            {267, 78},
            {268, 74},
            {269, 77},
            {280, 57},
            {281, 71},
            {282, 83},
            {283, 70},
            {284, 72},
            {290, 58},
            {291, 59},
            {292, 60},
            {293, 61},
            {294, 62},
            {295, 63},
            {296, 64},
            {297, 65},
            {298, 66},
            {299, 67},
            {300, 68},
            {301, 69},
            {302, 104},
            {303, 105},
            {304, 106},
            {305, 107},
            {306, 108},
            {307, 109},
            {308, 110},
            {309, 111},
            {310, 112},
            {311, 113},
            {312, 114},
            {313, 115},
            {320, 98},
            {321, 89},
            {322, 90},
            {323, 91},
            {324, 92},
            {325, 93},
            {326, 94},
            {327, 95},
            {328, 96},
            {329, 97},
            {330, 220},
            {332, 85},
            {334, 87},
            {335, 88},
            {336, 103},
            {340, 225},
            {341, 224},
            {342, 226},
            {344, 229},
            {345, 228},
            {346, 230}
        };
        for (int[] pair : pairs) { TO_SDL[pair[0]] = pair[1]; TO_API[pair[1]] = pair[0]; }
    }
    private InputCodes() {}
    public static int toSdl(int key) { return key >= 0 && key < TO_SDL.length ? TO_SDL[key] : -1; }
    public static int toApi(int key) { return key >= 0 && key < TO_API.length ? TO_API[key] : -1; }
    public static int mouseToSdl(int button) {
        return switch (button) { case 0 -> 1; case 1 -> 3; case 2 -> 2; default -> button >= 3 && button <= 7 ? button + 1 : -1; };
    }
    public static int mouseToApi(int button) {
        return switch (button) { case 1 -> 0; case 3 -> 1; case 2 -> 2; default -> button >= 4 && button <= 8 ? button - 1 : -1; };
    }
    public static int modifiers(int mask) {
        return ((mask & 3) != 0 ? 1 : 0) | ((mask & 192) != 0 ? 2 : 0)
                | ((mask & 768) != 0 ? 4 : 0) | ((mask & 3072) != 0 ? 8 : 0)
                | ((mask & 8192) != 0 ? 16 : 0) | ((mask & 4096) != 0 ? 32 : 0);
    }
    public static int action(int value) { return value == -1 ? 2 : value; }
}
