package com.voidreclaimer.machine.press;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PressMotionTest {
    @Test
    void theRamIsUpAtBothEndsOfAStrokeAndDownWhenItHits() {
        assertEquals(0f, PressMotion.down(0f));
        assertEquals(0f, PressMotion.down(1f));
        assertEquals(1f, PressMotion.down(PressMotion.HIT), 1e-5f);
        assertEquals(1f, PressMotion.down(PressMotion.LEAVE), 1e-5f);
        assertEquals(28, PressMotion.hitTick(40));
        assertEquals(1, PressMotion.hitTick(1), "the shortest stroke is heard too");
        float before = 0f;
        for (int tick = 1; tick <= 1000; tick++) {
            float now = PressMotion.down(tick / 1000f);
            assertTrue(tick / 1000f <= PressMotion.HIT ? now >= before : now <= before + 1e-5f, "it turned back at " + tick);
            assertTrue(Math.abs(now - before) < 0.02f, "it jumped at " + tick);
            before = now;
        }
    }

    @Test
    void aClientsRamGoesWithTheServersCount() {
        for (int tick = 0; tick < 40; tick++) {
            assertEquals(tick + 1, PressMotion.follow(tick, tick + 1, 40));
        }
        int drawn = 0;
        for (int tick = 0; tick < 12; tick++) {
            drawn = PressMotion.follow(drawn, 20, 40);
        }
        assertEquals(20, drawn, "a client that comes late catches up, and no further");
        assertEquals(5, PressMotion.follow(0, 20, 40), "but not in one step");
    }

    @Test
    void shortOfPowerTheRamWaitsAndNeverGoesBack() {
        // The server does one tick in two and tells its count every ten; the client counts every tick between.
        int server = 0, count = 0, drawn = 0;
        for (int tick = 1; tick < 78; tick++) {
            server += tick % 2;
            count = Math.min(40, tick % 10 == 0 ? server : count + 1);
            int next = PressMotion.follow(drawn, count, 40);
            assertTrue(next >= drawn, "it went back from " + drawn + " to " + next + " at " + tick);
            drawn = next;
        }
        assertTrue(drawn >= 38, "it is at " + drawn);
    }

    @Test
    void aNewStrokeBeginsAtTheTopAndABrokenOneGoesBackThere() {
        assertEquals(1, PressMotion.follow(39, 1, 40));
        assertEquals(PressMotion.down(0.5f / 40), PressMotion.between(39, 1, 0.5f, 40), 1e-6f, "not back through the last stroke");
        assertEquals(15, PressMotion.follow(20, 0, 40), "what it pressed was taken off");
        assertEquals(PressMotion.down(17.5f / 40), PressMotion.between(20, 15, 0.5f, 40), 1e-6f);
        assertEquals(0, PressMotion.follow(3, 0, 40), "it does not wait for a stroke that is over");
        // A stroke set very short still moves: it never waits the whole of it.
        assertEquals(1, PressMotion.follow(5, 1, 5));
    }

    @Test
    void theRamPressesAThingFlatAndNeverGoesThroughIt() {
        float high = 2.8f / 16f;
        assertEquals(high, PressMotion.height(high, 0f));
        for (int step = 0; step <= 100; step++) {
            float down = step / 100f;
            assertTrue(PressMotion.height(high, down) <= PressMotion.ROOM - PressMotion.TRAVEL * down + 1e-6f, "through it at " + down);
        }
        assertEquals(0.25f / 16f, PressMotion.height(high, 1f), 1e-6f);
        assertEquals(0.2f / 16f, PressMotion.height(0.2f / 16f, 1f), 1e-6f, "a flat thing is as it was");
    }

    @Test
    void whatItMadeLiesOnTheEmptyPads() {
        assertArrayEquals(new int[] {-1, -1, -1, -1}, PressMotion.lying(new int[12]));
        assertArrayEquals(new int[] {4, 4, 4, 4}, PressMotion.lying(new int[] {0, 0, 0, 0, 9, 1, 0, 0, 0, 0, 0, 0}), "four of a full stack");
        assertArrayEquals(new int[] {4, 6, 6, -1}, PressMotion.lying(new int[] {0, 0, 0, 0, 1, 0, 2, 0, 0, 0, 0, 0}), "one pad for each thing there is");
        assertArrayEquals(new int[] {0, 5, 2, 7}, PressMotion.lying(new int[] {1, 0, 1, 0, 0, 1, 0, 3, 0, 0, 0, 0}), "what waits keeps its own pad");
        assertArrayEquals(new int[] {0, 1, 2, 3}, PressMotion.lying(new int[] {1, 1, 1, 1, 5, 0, 0, 0, 0, 0, 0, 0}), "a full bed shows only what waits");
    }

    @Test
    void itsLightsComeOnAtOnceAndGoOutAfterAWhile() {
        assertTrue(PressMotion.lit(false, 0));
        assertTrue(PressMotion.lit(true, PressMotion.LIGHT_TICKS - 1), "a short wait does not put them out");
        assertFalse(PressMotion.lit(true, PressMotion.LIGHT_TICKS));
        assertFalse(PressMotion.lit(false, 1), "a wait does not put them on");
    }
}
