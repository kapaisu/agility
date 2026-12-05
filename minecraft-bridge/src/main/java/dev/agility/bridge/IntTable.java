package dev.agility.bridge;

import java.util.Arrays;

final class IntTable {
    private int[] keys;
    private int[] values;
    private int size;

    IntTable(int capacity) {
        keys = new int[Integer.highestOneBit(Math.max(16, capacity) - 1) << 1];
        values = new int[keys.length];
        Arrays.fill(keys, -1);
    }

    int get(int key) {
        int mask = keys.length - 1;
        for (int slot = mix(key) & mask; ; slot = (slot + 1) & mask) {
            int current = keys[slot];
            if (current == key) { return values[slot]; }
            if (current == -1) { return -1; }
        }
    }

    void put(int key, int value) {
        if ((size + 1) * 2 > keys.length) { grow(); }
        int mask = keys.length - 1;
        for (int slot = mix(key) & mask; ; slot = (slot + 1) & mask) {
            if (keys[slot] == key) { values[slot] = value; return; }
            if (keys[slot] == -1) {
                keys[slot] = key;
                values[slot] = value;
                size++;
                return;
            }
        }
    }

    void clear() {
        Arrays.fill(keys, -1);
        size = 0;
    }

    private void grow() {
        int[] oldKeys = keys, oldValues = values;
        keys = new int[oldKeys.length * 2];
        values = new int[keys.length];
        Arrays.fill(keys, -1);
        size = 0;
        for (int i = 0; i < oldKeys.length; i++) {
            if (oldKeys[i] != -1) { put(oldKeys[i], oldValues[i]); }
        }
    }

    private static int mix(int key) {
        int h = key * 0x9e3779b9;
        return h ^ (h >>> 16);
    }
}
