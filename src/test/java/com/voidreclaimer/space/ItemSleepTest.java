package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** The pure parts of {@link ItemSleep}: when an item falls asleep, its one full tick in each wake, what wakes it, and a ship's step. */
class ItemSleepTest {
    private static final int AFTER = 40;
    private static final int EVERY = 20;

    /** Runs {@code ticks} ticks from {@code first}, the item still and free, and returns which ticks were light. */
    private static boolean[] run(ItemSleep.Clock clock, int first, int ticks, int id, boolean canSleep, int[] asked) {
        boolean[] light = new boolean[ticks];
        for (int i = 0; i < ticks; i++) {
            light[i] = clock.tick(true, false, first + i, id, AFTER, EVERY, () -> {
                asked[0]++;
                return canSleep;
            });
        }
        return light;
    }

    @Test
    void aStillItemSleepsAfterTheWholeWaitAndNotBefore() {
        for (int id : new int[] {0, 7, 19, 1_000_003}) {
            ItemSleep.Clock clock = new ItemSleep.Clock();
            int[] asked = {0};
            boolean[] light = run(clock, 1, 120, id, true, asked);
            for (int i = 0; i < 120; i++) {
                int tick = 1 + i;
                boolean expected = tick > AFTER && Math.floorMod(tick + id, EVERY) != 0;
                assertEquals(expected, light[i], "entity " + id + " at its still tick " + tick);
            }
            assertTrue(clock.asleep(), "entity " + id + " sleeps after 120 still ticks");
        }
    }

    @Test
    void aSleepingItemTakesOneFullTickInEachWakeEvery() {
        ItemSleep.Clock clock = new ItemSleep.Clock();
        int[] asked = {0};
        run(clock, 1, AFTER, 3, true, asked);
        boolean[] light = run(clock, AFTER + 1, 200, 3, true, asked);
        int full = 0;
        for (boolean each : light) {
            full += each ? 0 : 1;
        }
        assertEquals(200 / EVERY, full, "full ticks in 200 sleeping ticks");
        // The slower facts are read once after the wait and once after each full tick, never on every light tick.
        assertTrue(asked[0] <= 200 / EVERY + 1, "asked " + asked[0] + " times");
    }

    @Test
    void aSpeedOrAHoldWakesItAtOnceAndTheWaitStartsAgain() {
        for (boolean held : new boolean[] {false, true}) {
            ItemSleep.Clock clock = new ItemSleep.Clock();
            int[] asked = {0};
            run(clock, 1, 100, 1, true, asked);
            assertTrue(clock.asleep());
            assertFalse(clock.tick(held, held, 101, 1, AFTER, EVERY, () -> true), held ? "held" : "moving");
            assertFalse(clock.asleep());
            assertEquals(0, clock.still());
            boolean[] light = run(clock, 102, AFTER, 1, true, asked);
            for (boolean each : light) {
                assertFalse(each, "light before the whole wait again");
            }
        }
    }

    @Test
    void anItemThatMayNotSleepNeverTakesALightTickAndIsAskedOnlyOnceAWake() {
        ItemSleep.Clock clock = new ItemSleep.Clock();
        int[] asked = {0};
        boolean[] light = run(clock, 1, 400, 5, false, asked);
        for (boolean each : light) {
            assertFalse(each);
        }
        assertFalse(clock.asleep());
        assertTrue(asked[0] <= (400 - AFTER) / EVERY + 1, "asked " + asked[0] + " times in 360 ticks");
    }

    @Test
    void aFullTickIsOneInWakeEveryAndOneIsEveryTick() {
        int full = 0;
        for (int tick = 0; tick < 100; tick++) {
            full += ItemSleep.fullTick(tick, 13, EVERY) ? 1 : 0;
        }
        assertEquals(5, full);
        assertTrue(ItemSleep.fullTick(17, 3, 1));
        assertTrue(ItemSleep.fullTick(-3, 3, EVERY), "a negative sum still picks a tick");
    }

    @Test
    void aShipsStepIsItsMovePlusItsTurnAtItsRadius() {
        double[] last = {0, 0, 0, 0, 0, 0, 1};
        assertEquals(0.0, ItemSleep.step(last, new Vector3d(), new Quaterniond(), 10.0), 1e-12);
        assertEquals(5.0, ItemSleep.step(last, new Vector3d(3, 4, 0), new Quaterniond(), 10.0), 1e-9);
        assertEquals(0.1 * 10.0, ItemSleep.step(last, new Vector3d(), new Quaterniond().rotateY(0.1), 10.0), 1e-9);
        // The same turn, its quaternion's sign flipped.
        Quaterniond flipped = new Quaterniond().rotateY(0.1);
        flipped.set(-flipped.x, -flipped.y, -flipped.z, -flipped.w);
        assertEquals(1.0, ItemSleep.step(last, new Vector3d(), flipped, 10.0), 1e-9);
    }
}
