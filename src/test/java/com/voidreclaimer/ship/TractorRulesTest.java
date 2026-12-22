package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.api.body.SizeClass;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.TestBigBodies;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

/** How heavy a vessel a body's Tractor Beam drags, by its size class: a Drone 50, a Diver 100, a Mech 200, the bigger classes as the Mech. */
class TractorRulesTest {
    private static final double CONFIG = 200.0;
    private static final List<SizeClass> BUILT_IN = List.copyOf(BuiltinBodies.SIZE_CLASSES.values());

    private static double most(net.minecraft.resources.ResourceKey<SizeClass> key) {
        return TractorRules.mostMass(BuiltinBodies.SIZE_CLASSES.get(key), BUILT_IN, CONFIG);
    }

    @Test
    void aDroneDragsFiftyAMechTwoHundred() {
        assertEquals(50.0, most(BuiltinBodies.DRONE_SIZE));
        assertEquals(100.0, most(BuiltinBodies.DIVER_SIZE), "a Diver (the owner, 2026-12-22)");
        assertEquals(200.0, most(BuiltinBodies.MECH_SIZE));
    }

    @Test
    void theBiggerClassesTakeTheMechsNumber() {
        for (SizeClass size : List.of(BuiltinBodies.SIZE_CLASSES.get(BuiltinBodies.COLOSSUS_SIZE), TestBigBodies.SKIFF.size, TestBigBodies.FREIGHTER.size,
                TestBigBodies.LEVIATHAN.size)) {
            assertTrue(size.tractorMostMass().isEmpty(), size + " sets its own number");
            assertEquals(200.0, TractorRules.mostMass(size, BUILT_IN, 999.0), size.toString());
        }
    }

    @Test
    void aBiggerClassTakesTheNearestSmallerOneThatSetsANumber() {
        SizeClass small = new SizeClass(1.0, 0).tractorPulling(10.0);
        SizeClass middle = new SizeClass(1.0, 1).tractorPulling(500.0);
        SizeClass big = new SizeClass(1.0, 3);
        SizeClass bigger = new SizeClass(1.0, 4).tractorPulling(1_000.0);
        List<SizeClass> all = List.of(small, middle, big, bigger);
        assertEquals(500.0, TractorRules.mostMass(big, all, CONFIG), "it took a number from beyond the nearest smaller class");
        assertEquals(10.0, TractorRules.mostMass(small, all, CONFIG));
        assertEquals(1_000.0, TractorRules.mostMass(bigger, all, CONFIG));
    }

    @Test
    void withNoNumberAnywhereTheConfigHolds() {
        SizeClass lone = new SizeClass(1.0, 2);
        SizeClass bigger = new SizeClass(1.0, 5).tractorPulling(10.0);
        assertEquals(CONFIG, TractorRules.mostMass(lone, List.of(lone, bigger), CONFIG), "a bigger class's number reached down");
    }

    /** The tooltip states the rule: its numbers are the built-in ones. */
    @Test
    void theTooltipNamesTheBuiltInNumbers() throws Exception {
        JsonObject lang;
        try (Reader in = new InputStreamReader(TractorRulesTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
        String line = lang.get("item.void_reclaimer.tractor_beam.tooltip").getAsString();
        String expected = "up to " + Math.round(BuiltinBodies.DRONE_TRACTOR_MOST_MASS) + " mass on a Drone, " + Math.round(BuiltinBodies.DIVER_TRACTOR_MOST_MASS)
                + " on a Diver, " + Math.round(BuiltinBodies.MECH_TRACTOR_MOST_MASS)
                + " on a Mech or bigger";
        assertTrue(line.contains(expected), "the tooltip doesn't say '" + expected + "': " + line);
    }
}
