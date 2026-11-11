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
}
