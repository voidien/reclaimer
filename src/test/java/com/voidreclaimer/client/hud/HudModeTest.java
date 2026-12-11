package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.VoidReclaimer;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The HUD modes' rules (the owner's answer n1202k-ui-hud-modes): the key's order and what each mode hides. */
class HudModeTest {
    private static final ResourceLocation HINT = VoidReclaimer.id("hint");
    private static final ResourceLocation OBJECTIVE = VoidReclaimer.id("pinned_objective");
    private static final List<ResourceLocation> TO_FLY_BY = List.of(VoidReclaimer.id("bottom_left"), VoidReclaimer.id("right_of_hotbar"),
            VoidReclaimer.id("top_centre"), VoidReclaimer.id("pilot"), VoidReclaimer.id("flight"), VoidReclaimer.id("dust_meter"),
            VoidReclaimer.id("prograde"), VoidReclaimer.id("black_hole_marks"));
    private static final ResourceLocation VANILLA_HOTBAR = ResourceLocation.withDefaultNamespace("hotbar");

    @Test
    void theKeyStepsFullNoHintsMinimalHiddenAndBack() {
        assertEquals(HudMode.NO_HINTS, HudMode.FULL.next());
        assertEquals(HudMode.MINIMAL, HudMode.NO_HINTS.next());
        assertEquals(HudMode.HIDDEN, HudMode.MINIMAL.next());
        assertEquals(HudMode.FULL, HudMode.HIDDEN.next());
    }

    @Test
    void fullHidesNothing() {
        assertFalse(HudMode.FULL.hides(HINT));
        assertFalse(HudMode.FULL.hides(OBJECTIVE));
        TO_FLY_BY.forEach(id -> assertFalse(HudMode.FULL.hides(id), id.toString()));
    }

    @Test
    void noHintsHidesTheHintCardsOnly() {
        assertTrue(HudMode.NO_HINTS.hides(HINT));
        assertFalse(HudMode.NO_HINTS.hides(OBJECTIVE));
        TO_FLY_BY.forEach(id -> assertFalse(HudMode.NO_HINTS.hides(id), id.toString()));
    }

    @Test
    void minimalKeepsTheReadingsToFlyByAndDropsTheRest() {
        assertTrue(HudMode.MINIMAL.hides(HINT));
        HudMode.EXTRAS.forEach(id -> assertTrue(HudMode.MINIMAL.hides(id), id.toString()));
        TO_FLY_BY.forEach(id -> assertFalse(HudMode.MINIMAL.hides(id), id.toString()));
    }

    @Test
    void hiddenHidesEveryLayerOfOursButTheScreenEdgeEffectsAndNoneOfVanillas() {
        TO_FLY_BY.forEach(id -> assertTrue(HudMode.HIDDEN.hides(id), id.toString()));
        assertTrue(HudMode.HIDDEN.hides(HINT));
        HudMode.EFFECTS.forEach(id -> assertFalse(HudMode.HIDDEN.hides(id), id.toString()));
        assertFalse(HudMode.HIDDEN.hides(VANILLA_HOTBAR));
        assertFalse(HudMode.HIDDEN.hides(ResourceLocation.fromNamespaceAndPath("create", "goggle_info")));
    }

    @Test
    void eachModeHasItsOwnLine() {
        assertEquals("message.void_reclaimer.hud_mode.no_hints", HudMode.NO_HINTS.messageKey());
        assertEquals("message.void_reclaimer.hud_mode.hidden", HudMode.HIDDEN.messageKey());
    }

    /** "No dust detected" and lines like it say nothing is happening: only the full HUD keeps them (the UI audit's top centre). */
    @Test
    void onlyTheFullHudKeepsLinesThatSayNothingIsHappening() {
        assertTrue(HudMode.FULL.showsIdleLines());
        assertFalse(HudMode.NO_HINTS.showsIdleLines());
        assertFalse(HudMode.MINIMAL.showsIdleLines());
        assertFalse(HudMode.HIDDEN.showsIdleLines());
    }

    @Test
    void theModesGoRoundInFourAsQuickShGuiCounts() {
        // tools/client-test/quick.sh gui presses F6 twice with no screen open, then twice more to bring the HUD mode back round:
        // that holds only while there are four modes and F6 steps one at a time.
        assertEquals(4, HudMode.values().length, "quick.sh gui's four presses no longer bring the mode back round");
        HudMode mode = HudMode.MINIMAL;
        for (int i = 0; i < 4; i++) {
            mode = mode.next();
        }
        assertEquals(HudMode.MINIMAL, mode);
    }
}
