package com.voidreclaimer.body.runner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.fabricator.StorageRefusal;
import java.util.EnumSet;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The numbers of a Runner's trip, and what its screen's words stand for. */
class RunnerRulesTest {
    @Test
    void aLegTakesItsWayAtADronesSpeedAndNeverLongerThanItsRange() {
        assertEquals(100, RunnerRules.legTicks(35.0, 0.35, 96.0));
        assertEquals(RunnerRules.SHORTEST_LEG, RunnerRules.legTicks(0.5, 0.35, 96.0), "beside its home");
        assertEquals(RunnerRules.legTicks(96.0, 0.35, 96.0), RunnerRules.legTicks(5_000.0, 0.35, 96.0), "a body that has flown off");
    }

    @Test
    void bringFillsUpToOneStackAndNoFurther() {
        assertEquals(64, RunnerRules.wanted(0, 64));
        assertEquals(24, RunnerRules.wanted(40, 64));
        assertEquals(0, RunnerRules.wanted(64, 64));
        assertEquals(0, RunnerRules.wanted(300, 64));
        assertEquals(1, RunnerRules.wanted(15, 16));
    }

    /** Of an item both filters let through a full stack stays, or the bot would fly the same one to and fro. */
    @Test
    void anItemItAlsoBringsStaysAtOneStack() {
        assertTrue(RunnerRules.spare(false, 10, 10, 64), "one it only sends home goes, however little");
        assertFalse(RunnerRules.spare(true, 64, 64, 64));
        assertFalse(RunnerRules.spare(true, 100, 64, 64), "36 would stay");
        assertTrue(RunnerRules.spare(true, 128, 64, 64));
        for (int have = 0; have <= 256; have++) {
            for (int count = 1; count <= Math.min(have, 64); count++) {
                assertTrue(!RunnerRules.spare(true, have, count, 64) || RunnerRules.wanted(have - count, 64) == 0, have + " less " + count + " would be fetched again");
            }
        }
    }

    @Test
    void theBotIsAtEachEndWhenItLeavesAndArrives() {
        Vec3 from = new Vec3(1, 2, 3);
        Vec3 to = new Vec3(11, 2, 3);
        assertEquals(0.0, RunnerRules.along(100, 140, 100));
        assertEquals(1.0, RunnerRules.along(100, 140, 140));
        assertEquals(1.0, RunnerRules.along(100, 140, 900), "late word of the end leaves it there");
        assertEquals(0.0, RunnerRules.along(100, 140, 40), "a clock behind the server's");
        assertEquals(1.0, RunnerRules.along(100, 100, 100), "no way to go");
        assertTrue(RunnerRules.at(from, to, 0.0).distanceTo(from) < 1e-9 && RunnerRules.at(from, to, 1.0).distanceTo(to) < 1e-9);
        assertTrue(RunnerRules.at(from, to, 0.5).y > 3.0, "it arches over the way, clear of the body's head");
        double last = 0;
        for (int tick = 101; tick <= 140; tick++) {
            double along = RunnerRules.along(100, 140, tick);
            assertTrue(along > last, "it goes back at " + tick);
            last = along;
        }
    }

    @Test
    void aStatusThatKeepsItHomeIsSaidAndOneThatDoesNotIsNot() {
        assertEquals(EnumSet.of(RunnerStatus.IDLE, RunnerStatus.READY, RunnerStatus.NO_FILTERS),
                EnumSet.copyOf(java.util.Arrays.stream(RunnerStatus.values()).filter(status -> !status.blocked()).toList()));
        assertEquals(RunnerStatus.IDLE, RunnerStatus.of(99), "a value of a later version");
        assertEquals(RunnerStatus.NO_POWER, RunnerStatus.of(RunnerStatus.NO_POWER.ordinal()));
    }

    /** A trip between two looks does not make a lasting reason new; having nothing left to do, or another reason, does. */
    @Test
    void aReasonIsToldAgainOnlyOnceItIsOver() {
        assertEquals(RunnerStatus.NO_PLACE_HOME, RunnerStatus.NO_PLACE_HOME.told(RunnerStatus.IDLE));
        assertEquals(RunnerStatus.NO_PLACE_HOME, RunnerStatus.READY.told(RunnerStatus.NO_PLACE_HOME), "a trip ended the reason");
        assertEquals(RunnerStatus.IDLE, RunnerStatus.IDLE.told(RunnerStatus.NO_PLACE_HOME), "with nothing left to do it still stands");
        assertEquals(RunnerStatus.IDLE, RunnerStatus.NO_FILTERS.told(RunnerStatus.NO_PLACE_HOME));
        assertEquals(RunnerStatus.NO_POWER, RunnerStatus.NO_POWER.told(RunnerStatus.NO_PLACE_HOME));
    }

    /** The storage's own reasons, so the Runner and the Fabricator's screen never tell two stories. */
    @Test
    void aStorageThatRefusesIsToldApartAsItTellsIt() {
        assertEquals(RunnerStatus.NO_STORAGE_HOME, RunnerStatus.of(StorageRefusal.NO_STORAGE));
        assertEquals(RunnerStatus.NO_PLACE_HOME, RunnerStatus.of(StorageRefusal.NO_PLACE));
        assertEquals(RunnerStatus.NO_ROOM_HOME, RunnerStatus.of(StorageRefusal.FULL));
    }

    /** A stack on a leg this version does not know is handed over, not dropped with the trip. */
    @Test
    void anUnknownLegReadsAsHeld() {
        assertEquals(RunnerTrip.Leg.HELD, RunnerTrip.Leg.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("sideways")).getOrThrow());
        for (RunnerTrip.Leg leg : RunnerTrip.Leg.values()) {
            assertEquals(leg, RunnerTrip.Leg.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive(leg.getSerializedName())).getOrThrow());
        }
    }
}
