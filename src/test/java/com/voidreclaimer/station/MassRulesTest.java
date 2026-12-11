package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class MassRulesTest {
    @Test
    void theMassIsKeptFromNoneToOne() {
        assertEquals(0.0, MassRules.mass(-2.0));
        assertEquals(0.0, MassRules.mass(Double.NaN));
        assertEquals(0.3, MassRules.mass(0.3));
        assertEquals(1.0, MassRules.mass(40.0));
    }

    @Test
    void powerIsABasePlusMoreByTheMassSet() {
        assertEquals(5, MassRules.fePerTick(0.0, 5, 40));
        assertEquals(15, MassRules.fePerTick(0.25, 5, 40));
        assertEquals(45, MassRules.fePerTick(1.0, 5, 40));
        assertEquals(45, MassRules.fePerTick(3.0, 5, 40));
        // Any mass at all costs more than none.
        assertEquals(6, MassRules.fePerTick(0.001, 5, 40));
    }

    @Test
    void aFieldPushesByTheWeightOfTheMassSet() {
        net.minecraft.world.phys.Vec3 down = new net.minecraft.world.phys.Vec3(0, -com.voidreclaimer.space.GravityField.NORMAL, 0);
        // Normal gravity on a full block of 10 kg for a second: 32 blocks a second each second times 10.
        assertEquals(-320.0, MassRules.impulse(down, 1.0, 10.0, 1.0).y, 1.0E-9);
        assertEquals(-80.0, MassRules.impulse(down, 0.5, 10.0, 0.5).y, 1.0E-9);
        assertEquals(0.0, MassRules.impulse(down, 0.0, 10.0, 1.0).length(), 0.0);
        assertEquals(0.0, MassRules.impulse(down, Double.NaN, 10.0, 1.0).length(), 0.0);
        assertEquals(0.0, MassRules.impulse(down, 1.0, -5.0, 1.0).length(), 0.0);
        assertEquals(-320.0, MassRules.impulse(down, 7.0, 10.0, 1.0).y, 1.0E-9);
    }

    @Test
    void aVesselFeelsItsMassBlocksWeightOverItsOwn() {
        assertEquals(0.25, MassRules.share(10.0, 40.0), 1e-12);
        assertEquals(2.5, MassRules.share(10.0, 4.0), 1e-12, "lighter than its mass blocks: pulled harder than they are");
        assertEquals(0.0, MassRules.share(0.0, 40.0));
        assertEquals(0.0, MassRules.share(10.0, 0.0), "a vessel weighed as none");
    }
}
