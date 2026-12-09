package com.voidreclaimer.client.sound;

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
        AmbienceContact aboard = new AmbienceContact(true, false, false);
        assertTrue(aboard.shipHum());
        assertFalse(aboard.wreckElectrics() || aboard.cutting());
        AmbienceContact wreck = new AmbienceContact(false, true, false);
        assertTrue(wreck.wreckElectrics());
        assertFalse(wreck.shipHum() || wreck.cutting());
        AmbienceContact rock = new AmbienceContact(false, false, true);
        assertTrue(rock.cutting());
        assertFalse(rock.shipHum() || rock.wreckElectrics());
    }

    private static final java.util.function.Predicate<String> WRECK = name -> name.startsWith("relic_");
    private static final java.util.function.Predicate<String> ROCK = name -> name.startsWith("asteroid_");

    @Test
    void whatTheBodyTouchesSaysWhatItHears() {
        java.util.List<String> nothing = java.util.List.of();
        assertFalse(AmbienceContact.of(false, nothing, WRECK, null, ROCK).heard(), "open space");
        assertFalse(AmbienceContact.of(false, java.util.List.of("stone", "asteroid_ice"), WRECK, null, ROCK).heard(), "resting on rock, not cutting");
        assertTrue(AmbienceContact.of(false, java.util.List.of("stone", "relic_hull"), WRECK, null, ROCK).wreckElectrics(), "held to a wreck's hull");
        assertFalse(AmbienceContact.of(false, java.util.List.of("stone"), WRECK, "relic_hull", ROCK).wreckElectrics(), "breaking a wreck's block without touching it");
        assertTrue(AmbienceContact.of(false, nothing, WRECK, "asteroid_ice", ROCK).cutting(), "cutting rock");
        assertFalse(AmbienceContact.of(false, nothing, WRECK, "relic_hull", ROCK).cutting(), "cutting a wreck is not rock");
        assertTrue(AmbienceContact.of(true, nothing, WRECK, null, ROCK).shipHum(), "aboard");
    }

    @Test
    void theLoopsLayer() {
        AmbienceContact all = new AmbienceContact(true, true, true);
        assertTrue(all.shipHum() && all.wreckElectrics() && all.cutting() && all.heard());
    }
}
