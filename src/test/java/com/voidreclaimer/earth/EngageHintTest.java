package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Who is shown "Hold Space to engage your thrusters" as it arrives over Earth (row n1123m-arrival-names-space). */
class EngageHintTest {
    @Test
    void aWalkingBodyIsToldAsItArrivesUnlessAModuleLandsIt() {
        assertTrue(EngageHint.onArrival(true, false), "a body that walks until it engages was not told");
        assertFalse(EngageHint.onArrival(false, false), "a body that always flies was told");
        assertFalse(EngageHint.onArrival(true, true), "a body with a Landing Module was told");
    }

    /** Its thrusters are engaged for it on its first arrival only, and only if it is one told (row n1220d-earth-first-fall). */
    @Test
    void aToldBodysThrustersAreEngagedOnItsFirstArrivalOnly() {
        assertTrue(EngageHint.engagesForIt(true, true), "a first arrival was not engaged");
        assertFalse(EngageHint.engagesForIt(true, false), "a later arrival was engaged");
        assertFalse(EngageHint.engagesForIt(false, true), "a body not told (a Drone, a lander) was engaged");
    }

    /** Coming back to the game off the ground over Earth, it is engaged as on a first arrival (row n1221j-earth-rejoin-thrusters). */
    @Test
    void aBodyThatRejoinsOffTheGroundOverEarthIsEngaged() {
        assertTrue(EngageHint.engagesOnRejoin(true, false, true), "a body back in mid-air over Earth was left to fall");
        assertFalse(EngageHint.engagesOnRejoin(true, true, true), "a body back on the ground was not left walking");
        assertFalse(EngageHint.engagesOnRejoin(false, false, true), "a body back in space was engaged");
        assertFalse(EngageHint.engagesOnRejoin(true, false, false), "a body no arrival engages (a Drone, a lander) was engaged");
    }

    @Test
    void aFirstVisitIsOneWithEarthNotYetVisited() {
        ResourceLocation space = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "deep_space");
        assertTrue(EngageHint.firstVisit(List.of()), "no dimension visited");
        assertTrue(EngageHint.firstVisit(List.of(space)), "only deep space");
        assertFalse(EngageHint.firstVisit(List.of(space, RuinedEarth.DIMENSION.location())), "Earth visited");
    }
}
