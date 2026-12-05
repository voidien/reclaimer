package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GravityGeneratorMenuTest {
    @Test
    void everyStepperHasAButtonOfItsOwn() {
        Set<Integer> seen = new HashSet<>(Set.of(GravityGeneratorMenu.SHAPE, GravityGeneratorMenu.MODE, GravityGeneratorMenu.SWITCH));
        for (int setting = GravityGeneratorMenu.RADIUS; setting <= GravityGeneratorMenu.STRENGTH; setting++) {
            for (boolean up : new boolean[] {false, true}) {
                for (boolean big : new boolean[] {false, true}) {
                    int button = GravityGeneratorMenu.button(setting, up, big);
                    assertTrue(seen.add(button), "button " + button + " is used twice");
                    assertTrue(button >= 0 && button < 128, "a menu button travels as one byte");
                    assertEquals(setting, GravityGeneratorMenu.setting(button));
                    int size = !big ? 1 : setting == GravityGeneratorMenu.STRENGTH ? GravityGeneratorMenu.BIG_STRENGTH : GravityGeneratorMenu.BIG_SIZE;
                    assertEquals(up ? size : -size, GravityGeneratorMenu.step(button));
                }
            }
        }
    }

    @Test
    void theChoiceButtonsAndUnknownOnesAreNoSteppers() {
        assertEquals(-1, GravityGeneratorMenu.setting(GravityGeneratorMenu.SHAPE));
        assertEquals(-1, GravityGeneratorMenu.setting(GravityGeneratorMenu.MODE));
        assertEquals(-1, GravityGeneratorMenu.setting(GravityGeneratorMenu.SWITCH), "the on/off switch steps no setting");
        assertTrue(GravityGeneratorMenu.SWITCH >= 0 && GravityGeneratorMenu.SWITCH < 128, "a menu button travels as one byte");
        assertEquals(-1, GravityGeneratorMenu.setting(-1));
        assertEquals(-1, GravityGeneratorMenu.setting(GravityGeneratorMenu.button(GravityGeneratorMenu.STRENGTH, true, true) + 1));
    }

    @Test
    void strengthStepsStayOnTheTenths() {
        double strength = 1.0;
        for (int i = 0; i < 10; i++) {
            strength = GravityGeneratorMenu.strengthAfter(strength, -1);
        }
        assertEquals(0.0, strength, "ten steps down from 1 is 0 exactly");
        assertEquals(-0.5, GravityGeneratorMenu.strengthAfter(0.0, -GravityGeneratorMenu.BIG_STRENGTH));
        assertEquals(0.4, GravityGeneratorMenu.strengthAfter(0.33, 1), "a strength a computer set off the tenths goes back onto them");
    }
}
