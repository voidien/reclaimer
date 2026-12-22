package com.voidreclaimer.client.render.body;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Which of a fixed number of texture slots each painted body skin has, the one seen longest ago giving its slot up when they are all taken.
 * A slot's texture keeps its id whoever has it, as the game keeps a render type for every texture id it was ever asked for.
 */
final class PaintSlots<K> {
    private final int size;
    private final Map<K, Integer> taken = new LinkedHashMap<>(16, 0.75f, true);

    PaintSlots(int size) {
        this.size = size;
    }

    /** The slot {@code key} has, or -1. Asking counts as seeing it. */
    int find(K key) {
        Integer slot = taken.get(key);
        return slot == null ? -1 : slot;
    }

    /** Gives {@code key}, which has none, a slot: a free one, else that of the key seen longest ago, which has none from then on. */
    int take(K key) {
        int slot = taken.size();
        if (slot >= size) {
            var eldest = taken.entrySet().iterator();
            slot = eldest.next().getValue();
            eldest.remove();
        }
        taken.put(key, slot);
        return slot;
    }

    int count() {
        return taken.size();
    }

    void clear() {
        taken.clear();
    }
}
