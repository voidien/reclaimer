package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.ship.DockingApproach;
import org.junit.jupiter.api.Test;

/** A script's approach ignores a clamp's refusal from before its command by the clamp's own memory: the two numbers are one. */
class DockingApproachMemoryTest {
    @Test
    void theApproachKnowsHowLongAClampRemembersARefusal() {
        assertEquals(DockingClampBlockEntity.REFUSAL_TICKS, DockingApproach.REFUSAL_MEMORY);
    }
}
