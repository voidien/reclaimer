package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.VoidReclaimer;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The owner's rule of 2026-12-14 for what waits for the HUD Link (docs/design/ui.md, "HUD Link"), piece by piece. */
class HudGateTest {
    /** The rule as the owner gave it: only these wait whole. */
    private static final Set<String> WAITING = Set.of("void_reclaimer:toggle_icons", "void_reclaimer:pilot", "void_reclaimer:held_down",
            "void_reclaimer:flight", "void_reclaimer:prograde", "void_reclaimer:drift", "void_reclaimer:lead", "void_reclaimer:docking", "void_reclaimer:planetary_grid",
            "void_reclaimer:pinned_objective", "void_reclaimer:signal_bars", "void_reclaimer:black_hole_marks", "void_reclaimer:discovery_marks", "void_reclaimer:death_marker",
            "void_reclaimer:way_home", "void_reclaimer:station_markers", "void_reclaimer:contacts", "void_reclaimer:radar", "void_reclaimer:pinned_blocks", "void_reclaimer:orbit_burn", "void_reclaimer:program_panels",
            "minecraft:experience_bar");
    /** And these clusters in part. */
    private static final Set<String> IN_PART = Set.of("void_reclaimer:bottom_left", "void_reclaimer:right_of_hotbar");
    /** The lines inside, true where one waits. */
    private static final Map<String, Boolean> LINES = Map.ofEntries(
            Map.entry("bottom_left/flight", true), Map.entry("bottom_left/flight_warning", false), Map.entry("bottom_left/tool", true),
            Map.entry("bottom_left/band_flight_warning", false), Map.entry("bottom_left/band_tether", false),
            Map.entry("bottom_left/band_black_hole", false), Map.entry("bottom_left/band_orbital_computer", false),
            Map.entry("bottom_left/band_closing", true),
            Map.entry("bottom_left/band_g_force", false), Map.entry("right_of_hotbar/pilot", true), Map.entry("right_of_hotbar/gravity", true),
            Map.entry("right_of_hotbar/ring_stop", false), Map.entry("right_of_hotbar/orbit_camera", false),
            Map.entry("top_centre/home_unreadable", false), Map.entry("top_centre/dust_sensor", false), Map.entry("top_centre/ore", false),
            Map.entry("top_centre/weather", false));

    private static Set<String> names(Set<ResourceLocation> ids) {
        Set<String> names = new TreeSet<>();
        ids.forEach(id -> names.add(id.toString()));
        return names;
    }

    @Test
    void everyPieceOfTheHudScreenIsOnExactlyOneSide() {
        for (ResourceLocation piece : HudPieces.ALL) {
            int sides = (HudGate.SHOWN.contains(piece) ? 1 : 0) + (HudGate.WAITS.contains(piece) ? 1 : 0) + (HudGate.PART.contains(piece) ? 1 : 0);
            assertEquals(1, sides, piece + " is on " + sides + " sides of the HUD Link's gate");
        }
        assertEquals(HudPieces.ALL.size(), HudGate.SHOWN.size() + HudGate.WAITS.size() + HudGate.PART.size(), "the gate names a piece the screen does not list");
    }

    @Test
    void thePiecesThatWaitAreTheOwnersList() {
        assertEquals(new TreeSet<>(WAITING), names(HudGate.WAITS));
        assertEquals(new TreeSet<>(IN_PART), names(HudGate.PART));
    }

    @Test
    void theMetersHintsWarningsAndSensorsNeverWait() {
        for (String shown : List.of("dust_meter", "hint", "boot", "falling", "g_force_edge", "link_static", "dust_sensor", "gravimeter",
                "ore_prospector", "relic_scanner", "signal_mapper", "swarm_status", "wreck_finder", "rock_markers", "top_centre")) {
            assertFalse(HudGate.waits(VoidReclaimer.id(shown), false), shown + " waits for the Link");
        }
        assertFalse(HudGate.waits(ResourceLocation.withDefaultNamespace("player_health"), false));
        assertFalse(HudGate.waits(ResourceLocation.withDefaultNamespace("food_level"), false));
        // Vanilla's own pieces and other mods' are never ours to gate.
        assertFalse(HudGate.waits(ResourceLocation.withDefaultNamespace("hotbar"), false));
        assertFalse(HudGate.waits(ResourceLocation.withDefaultNamespace("crosshair"), false));
        assertFalse(HudGate.waits(ResourceLocation.withDefaultNamespace("chat"), false));
    }

    @Test
    void aWaitingPieceShowsOnceTheHudIsComplete() {
        ResourceLocation death = VoidReclaimer.id("death_marker");
        assertTrue(HudGate.waits(death, false));
        assertFalse(HudGate.waits(death, true));
    }

    @Test
    void theLinesInsideTheClustersAreDecidedOneByOne() {
        assertEquals(LINES, HudGate.LINES);
        for (Map.Entry<String, Boolean> line : LINES.entrySet()) {
            assertEquals(!line.getValue(), HudGate.shows(line.getKey(), false), line.getKey() + " before the Link");
            assertTrue(HudGate.shows(line.getKey(), true), line.getKey() + " with the Link");
        }
        assertTrue(HudGate.shows("a line nobody listed", false));
    }

    @Test
    void theHudIsCompleteWithALinkOrWithTheGateOff() {
        assertFalse(HudGate.complete(true, false));
        assertTrue(HudGate.complete(true, true));
        assertTrue(HudGate.complete(false, false));
        assertTrue(HudGate.complete(false, true));
    }

    @Test
    void theReportSaysWhoseSwitchItIsAndWhatWaits() {
        List<String> waiting = HudGate.report(true, true, false, false);
        assertEquals("hud.needsLink: true (the server's)", waiting.get(0));
        assertEquals("HUD Link fitted: no; HUD complete: no", waiting.get(1));
        assertEquals("AR drawn (#void_reclaimer:ar_links): no", waiting.get(2));
        assertTrue(waiting.get(3).contains("void_reclaimer:death_marker"), waiting.get(3));
        assertTrue(waiting.get(4).contains("right_of_hotbar/pilot"), waiting.get(4));
        assertFalse(waiting.get(4).contains("ring_stop"), waiting.get(4));
        assertEquals(List.of("hud.needsLink: false (this game's file)", "HUD Link fitted: no; HUD complete: yes", "AR drawn (#void_reclaimer:ar_links): no"),
                HudGate.report(false, false, false, false));
        assertEquals("AR drawn (#void_reclaimer:ar_links): yes", HudGate.report(false, false, true, true).get(2));
    }
}
