package com.voidreclaimer.client.render.holo;

import com.voidreclaimer.client.hud.PerTick;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * What was worked out for a projector, kept until its content changes (its revision moves), or for one client tick when it follows
 * what moves in the world. Client render thread only.
 */
final class HoloCaches {
    private record Entry<T>(int revision, T value) {}

    /** A dot on a map: a block offset from the projector, east and south, and its colour without the flicker. */
    record MapDot(double x, double z, int rgb) {}

    private static final Map<HoloProjectorBlockEntity, Entry<HoloTextLayout>> LAYOUTS = new WeakHashMap<>();
    private static final Map<HoloProjectorBlockEntity, PerTick<List<MapDot>>> DOTS = new WeakHashMap<>();

    private HoloCaches() {}

    static HoloTextLayout layout(HoloProjectorBlockEntity projector, Function<HoloProjectorBlockEntity, HoloTextLayout> build) {
        Entry<HoloTextLayout> entry = LAYOUTS.get(projector);
        if (entry == null || entry.revision != projector.revision()) {
            entry = new Entry<>(projector.revision(), build.apply(projector));
            LAYOUTS.put(projector, entry);
        }
        return entry.value;
    }

    /**
     * The dots a map shows this tick, gathered once a tick and shared by the frames until the next: what they mark only moves on a
     * tick, and gathering them searches the whole map's area. Gathered again at once when the map's radius changes.
     */
    static List<MapDot> dots(HoloProjectorBlockEntity projector, Supplier<List<MapDot>> gather) {
        return DOTS.computeIfAbsent(projector, unused -> new PerTick<>()).get(projector, projector.mapRadius(), gather);
    }
}
