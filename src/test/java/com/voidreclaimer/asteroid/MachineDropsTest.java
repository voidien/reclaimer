package com.voidreclaimer.asteroid;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class MachineDropsTest {
    @Test
    void halfOfOneItemIsOneItemHalfTheTime() {
        assertEquals(1, MachineDrops.kept(1, 0.5, 0.25));
        assertEquals(0, MachineDrops.kept(1, 0.5, 0.75));
    }

    @Test
    void wholeItemsAreKeptWhateverTheRoll() {
        assertEquals(2, MachineDrops.kept(4, 0.5, 0.99));
        assertEquals(3, MachineDrops.kept(5, 0.5, 0.1));
        assertEquals(2, MachineDrops.kept(5, 0.5, 0.9));
    }

    @Test
    void theEndsOfTheRangeAreExact() {
        assertEquals(0, MachineDrops.kept(3, 0.0, 0.0));
        assertEquals(3, MachineDrops.kept(3, 1.0, 0.99));
    }
}
