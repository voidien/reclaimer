package com.voidreclaimer.body.waker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.body.WakerStats;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A Waker's charge in numbers: what it costs, how near is near, and the motion of the pack over it. */
class WakerRulesTest {
    private static final WakerStats PACK = new WakerStats(8f, 5f, 8f);

    @Test
    void aChargeIsAHundredTicksAndFortyEnergy() {
        assertEquals(100, WakerRules.ticks(PACK));
        assertEquals(40f, WakerRules.price(PACK) * WakerRules.ticks(PACK), 1e-4f);
        assertEquals(1, WakerRules.ticks(new WakerStats(8f, 0f, 8f)), "one with no time still takes a tick");
    }

    @Test
    void justEnoughEnergyLastsToTheEnd() {
        float energy = 40f;
        for (int tick = 0; tick < 100; tick++) {
            assertTrue(WakerRules.affords(energy, WakerRules.price(PACK)), "short at tick " + tick);
            energy = Math.max(0f, energy - WakerRules.price(PACK));
        }
        assertFalse(WakerRules.affords(energy, WakerRules.price(PACK)));
        assertFalse(WakerRules.affords(0.3f, WakerRules.price(PACK)));
    }

    @Test
    void theReachIsToTheNearestPointOfABlock() {
        BlockPos block = new BlockPos(10, 0, 0);
        assertEquals(64.0, WakerRules.distanceSqr(new Vec3(2, 0.5, 0.5), block), 1e-9);
        assertEquals(64.0, WakerRules.distanceSqr(new Vec3(19, 0.5, 0.5), block), 1e-9);
        assertEquals(0.0, WakerRules.distanceSqr(new Vec3(10.5, 0.5, 0.5), block), 1e-9);
        assertEquals(3.0, WakerRules.distanceSqr(new Vec3(9, 2, -1), block), 1e-9, "across a corner");
    }

    @Test
    void theBoomReachesOutAndGoesBackFromWhereItWas() {
        WakerCharge on = new WakerCharge(100, -1, 100);
        assertEquals(0.0, WakerRules.out(WakerCharge.NONE, 500));
        assertEquals(0.0, WakerRules.out(on, 100));
        assertEquals(1.0, WakerRules.out(on, 112));
        assertEquals(1.0, WakerRules.out(on, 180));
        WakerCharge full = new WakerCharge(100, 200, 100);
        assertEquals(1.0, WakerRules.out(full, 200));
        assertEquals(0.0, WakerRules.out(full, 212));
        assertEquals(0.0, WakerRules.out(full, 9_000));
        WakerCharge tapped = new WakerCharge(100, 104, 100);
        double most = WakerRules.out(on, 104);
        assertTrue(most > 0.0 && most < 0.5);
        double last = most;
        for (double now = 104; now <= 116; now += 0.25) {
            double out = WakerRules.out(tapped, now);
            assertTrue(out <= last + 1e-9, "it jumps out again at " + now);
            last = out;
        }
        assertEquals(0.0, last, 1e-9);
    }

    @Test
    void theCoilNeverJumps() {
        for (WakerCharge charge : new WakerCharge[] {new WakerCharge(100, -1, 100), new WakerCharge(100, 200, 100), new WakerCharge(100, 105, 100)}) {
            double before = WakerRules.turned(charge, 100);
            double speed = 0.0;
            for (double now = 100.25; now < 230; now += 0.25) {
                double turned = WakerRules.turned(charge, now);
                double step = (turned - before + 720) % 360;
                assertTrue(step <= WakerRules.SPIN * 0.25 + 1e-6, "from " + before + " to " + turned + " at " + now);
                assertTrue(Math.abs(step - speed) < 0.4, "its speed jumps from " + speed + " to " + step + " at " + now);
                speed = step;
                before = turned;
            }
        }
        assertEquals(WakerRules.turned(new WakerCharge(100, 200, 100), 212), WakerRules.turned(new WakerCharge(100, 200, 100), 900), 1e-9, "it stands still at rest");
        assertTrue(Math.abs(WakerRules.turned(new WakerCharge(100, -1, 100), 150) - WakerRules.turned(new WakerCharge(100, -1, 100), 151)) > 1, "it turns");
    }

    @Test
    void theLineCountsToAHundred() {
        WakerCharge charge = new WakerCharge(100, -1, 100);
        assertEquals(0, WakerRules.percent(charge, 99));
        assertEquals(50, WakerRules.percent(charge, 150));
        assertEquals(100, WakerRules.percent(charge, 260));
    }
}
