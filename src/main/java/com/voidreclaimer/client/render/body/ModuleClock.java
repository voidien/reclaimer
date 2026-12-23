package com.voidreclaimer.client.render.body;

import com.google.common.collect.MapMaker;
import java.util.Map;

/**
 * The time the modules on each body move by, in ticks: the wearer's own time while the body has power, held where it is while it has none, so
 * a gear stops where it stands and goes on from there. A body not yet seen with power has its modules at rest.
 */
final class ModuleClock {
    private static final class Time {
        /** What the wearer's time is ahead of the modules'. */
        private double behind;
        /** Below 0 until the body is first seen with power. */
        private double at = -1.0;
        private boolean held;
    }

    private final Map<Object, Time> times = new MapMaker().weakKeys().makeMap();

    /** The time of {@code wearer}'s modules with its own time at {@code now}, below 0 while they are at rest; {@code runs} is whether it has power. */
    double at(Object wearer, double now, boolean runs) {
        Time time = times.computeIfAbsent(wearer, w -> new Time());
        if (!runs) {
            time.held = true;
            return time.at;
        }
        if (time.held) {
            time.held = false;
            time.behind = now - Math.max(0.0, time.at);
        }
        time.at = now - time.behind;
        return time.at;
    }
}
