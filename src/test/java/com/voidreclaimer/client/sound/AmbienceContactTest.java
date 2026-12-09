package com.voidreclaimer.client.sound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AmbienceContactTest {
    @Test
    void openSpaceIsSilent() {
        assertFalse(AmbienceContact.NONE.heard());
        assertFalse(AmbienceContact.NONE.shipHum() || AmbienceContact.NONE.wreckElectrics() || AmbienceContact.NONE.cutting());
    }

    @Test
    void eachContactPlaysItsOwnLoopAlone() {
        AmbienceContact aboard = new AmbienceContact(true, false, false, 0f);
        assertTrue(aboard.shipHum());
        assertFalse(aboard.wreckElectrics() || aboard.cutting());
        AmbienceContact wreck = new AmbienceContact(false, true, false, 0f);
        assertTrue(wreck.wreckElectrics());
        assertFalse(wreck.shipHum() || wreck.cutting());
        AmbienceContact rock = new AmbienceContact(false, false, true, 0f);
        assertTrue(rock.cutting());
        assertFalse(rock.shipHum() || rock.wreckElectrics());
    }

    private static final java.util.function.Predicate<String> WRECK = name -> name.startsWith("relic_");
    private static final java.util.function.Predicate<String> ROCK = name -> name.startsWith("asteroid_");
    private static final java.util.function.ToDoubleFunction<String> NO_PAD = name -> 0;
    private static final java.util.function.ToDoubleFunction<String> PAD = name -> name.equals("launch_pad") ? 0.6 : 0;

    @Test
    void whatTheBodyTouchesSaysWhatItHears() {
        java.util.List<String> nothing = java.util.List.of();
        assertFalse(AmbienceContact.of(false, nothing, WRECK, null, ROCK, NO_PAD).heard(), "open space");
        assertFalse(AmbienceContact.of(false, java.util.List.of("stone", "asteroid_ice"), WRECK, null, ROCK, NO_PAD).heard(), "resting on rock, not cutting");
        assertTrue(AmbienceContact.of(false, java.util.List.of("stone", "relic_hull"), WRECK, null, ROCK, NO_PAD).wreckElectrics(), "held to a wreck's hull");
        assertFalse(AmbienceContact.of(false, java.util.List.of("stone"), WRECK, "relic_hull", ROCK, NO_PAD).wreckElectrics(), "breaking a wreck's block without touching it");
        assertTrue(AmbienceContact.of(false, nothing, WRECK, "asteroid_ice", ROCK, NO_PAD).cutting(), "cutting rock");
        assertFalse(AmbienceContact.of(false, nothing, WRECK, "relic_hull", ROCK, NO_PAD).cutting(), "cutting a wreck is not rock");
        assertTrue(AmbienceContact.of(true, nothing, WRECK, null, ROCK, NO_PAD).shipHum(), "aboard");
    }

    @Test
    void aPadRumblesOnlyUnderfoot() {
        assertFalse(AmbienceContact.of(false, java.util.List.of("stone"), WRECK, null, ROCK, PAD).heard(), "off the pad");
        AmbienceContact on = AmbienceContact.of(false, java.util.List.of("stone", "launch_pad"), WRECK, null, ROCK, PAD);
        assertTrue(on.launchRumble() && on.heard(), "standing on a winding pad");
        assertEquals(0.6f, on.rumble(), 1e-6f, "the pad's own strength");
        assertFalse(on.shipHum() || on.wreckElectrics() || on.cutting(), "a pad is no other contact");
        assertFalse(AmbienceContact.of(false, java.util.List.of("launch_pad"), WRECK, null, ROCK, NO_PAD).launchRumble(), "a still pad is silent");
        assertFalse(new AmbienceContact(true, true, true, 0f).launchRumble(), "the other loops alone");
    }

    @Test
    void theLoopsLayer() {
        AmbienceContact all = new AmbienceContact(true, true, true, 1f);
        assertTrue(all.shipHum() && all.wreckElectrics() && all.cutting() && all.launchRumble() && all.heard());
        assertTrue(AmbienceContact.of(true, java.util.List.of("relic_hull", "launch_pad"), WRECK, "asteroid_ice", ROCK, PAD).launchRumble(),
                "a wreck beside the pad does not hide the rumble");
    }
}
