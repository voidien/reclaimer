package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** One stop of a ship is one crash for the body on its wall ({@link HullStop}). Speeds are in blocks a second here: only their sums matter. */
class HullStopTest {
    /** The crashes over 5 that come of what each tick took; the ship slows in every tick of {@code took} that took something but the last. */
    private static List<Double> crashes(boolean slowing, double... took) {
        HullStop stop = new HullStop();
        List<Double> told = new ArrayList<>();
        for (int i = 0; i < took.length + 2; i++) {
            double now = i < took.length ? took[i] : 0.0;
            double felt = stop.tick(100 + i, new Vec3(0.0, 0.0, -now), slowing && now > 0.0 && i < took.length - 1).length();
            if (felt > 5.0) {
                told.add(felt);
            }
        }
        return told;
    }

    @Test
    void aStopSeenInTwoStepsIsOneCrashOfItsWholeSpeed() {
        assertEquals(List.of(8.0), crashes(true, 4.0, 4.0), "8 b/s in two halves, neither over the line");
        assertEquals(List.of(20.0), crashes(true, 10.0, 10.0), "20 b/s in two halves, both over it");
        assertEquals(List.of(40.0), crashes(true, 12.0, 28.0), "40 b/s, a third first");
        assertEquals(List.of(8.0), crashes(true, 8.0), "8 b/s at once");
    }

    @Test
    void aHitOnAHullThatFliesOnIsToldAtOnce() {
        HullStop stop = new HullStop();
        assertEquals(6.0, stop.tick(1, new Vec3(0.0, 0.0, -6.0), false).length(), 1.0E-9);
        assertEquals(0.0, stop.tick(2, Vec3.ZERO, false).length(), 1.0E-9, "and not a second time");
        assertEquals(List.of(), crashes(false, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0), "a ship that brakes is no crash");
    }

    /** A body gone from the hull (seated, held, moved) leaves nothing to add to a later hit. */
    @Test
    void aStopLeftHalfWayIsForgotten() {
        HullStop stop = new HullStop();
        stop.tick(1, new Vec3(0.0, 0.0, -4.0), true);
        assertEquals(3.0, stop.tick(20, new Vec3(0.0, 0.0, -3.0), false).length(), 1.0E-9);
    }

    @Test
    void itIsToldAfterFiveTicksAtMost() {
        HullStop stop = new HullStop();
        for (int i = 1; i < HullStop.MOST_TICKS; i++) {
            assertEquals(0.0, stop.tick(i, new Vec3(0.0, 0.0, -2.0), true).length(), 1.0E-9);
        }
        assertEquals(10.0, stop.tick(HullStop.MOST_TICKS, new Vec3(0.0, 0.0, -2.0), true).length(), 1.0E-9);
    }
}
