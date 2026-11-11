package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ArtificialMassMenuTest {
    @Test
    void everyStepHasAButtonOfItsOwn() {
        Set<Integer> seen = new HashSet<>();
        for (boolean up : new boolean[] {false, true}) {
            for (boolean big : new boolean[] {false, true}) {
                int button = ArtificialMassMenu.button(up, big);
                assertTrue(seen.add(button), "button " + button + " is used twice");
                int size = big ? ArtificialMassMenu.BIG : 1;
                assertEquals(up ? size : -size, ArtificialMassMenu.step(button));
            }
        }
        assertEquals(0, ArtificialMassMenu.step(-1));
        assertEquals(0, ArtificialMassMenu.step(4));
    }

    @Test
    void massStepsStayOnTheTwentiethsAndInRange() {
        double mass = 1.0;
        for (int i = 0; i < 20; i++) {
            mass = ArtificialMassMenu.massAfter(mass, -1);
        }
        assertEquals(0.0, mass, "twenty steps down from 1 is 0 exactly");
        assertEquals(0.0, ArtificialMassMenu.massAfter(0.1, -ArtificialMassMenu.BIG), "never under 0");
        assertEquals(1.0, ArtificialMassMenu.massAfter(0.9, ArtificialMassMenu.BIG), "never over 1");
        assertEquals(0.75, ArtificialMassMenu.massAfter(1.0, -ArtificialMassMenu.BIG));
        assertEquals(0.4, ArtificialMassMenu.massAfter(0.33, 1), "a mass a computer set off the twentieths goes back onto them");
    }
}
