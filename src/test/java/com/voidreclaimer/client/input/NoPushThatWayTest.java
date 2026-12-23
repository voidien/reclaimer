package com.voidreclaimer.client.input;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.ship.PilotInput;
import org.junit.jupiter.api.Test;

/** The pilot is told once, as the key goes down, when no thruster pushes that way. */
class NoPushThatWayTest {
    private static final double[] ALL = {1, 1, 1, 1, 1, 1};

    private static PilotInput keys(String held) {
        return PilotInput.of(held.contains("w"), held.contains("s"), held.contains("d"), held.contains("a"), held.contains("u"), held.contains("n"),
                held.contains("r"), false, false, false, false, false);
    }

    @Test
    void eachWayWithNoThrusterIsNamed() {
        String[] key = {"w", "s", "d", "a", "u", "n"};
        for (int way = 0; way < 6; way++) {
            double[] reach = ALL.clone();
            reach[way] = 0;
            assertEquals(way, NoPushThatWay.asked(PilotInput.NONE, keys(key[way]), reach), NoPushThatWay.WAYS[way]);
            assertEquals(-1, NoPushThatWay.asked(PilotInput.NONE, keys(key[way ^ 1]), reach), "the other way of " + NoPushThatWay.WAYS[way] + " pushes");
        }
    }

    @Test
    void aHeldKeyIsToldOfOnce() {
        double[] noBack = {1, 0, 1, 1, 1, 1};
        assertEquals(-1, NoPushThatWay.asked(keys("s"), keys("s"), noBack));
        assertEquals(-1, NoPushThatWay.asked(keys("s"), keys("sd"), noBack), "another key pressed beside it");
        assertEquals(1, NoPushThatWay.asked(keys("w"), keys("s"), noBack), "straight from forward to back");
    }

    @Test
    void aWeakPushAndATurnAreNoNews() {
        assertEquals(-1, NoPushThatWay.asked(PilotInput.NONE, keys("s"), new double[] {1, 0.1, 1, 1, 1, 1}));
        assertEquals(-1, NoPushThatWay.asked(PilotInput.NONE, keys("r"), new double[6]));
    }
}
