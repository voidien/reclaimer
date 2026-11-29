package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.ship.Attitude;
import com.voidreclaimer.ship.HelmBlockEntity;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

class PilotHudLayerTest {
    @Test
    void farOutIsANoteThenAWarningByTheLargestCoordinate() {
        assertEquals(0, PilotHudLayer.farOut(999_999.0, 64.0, -999_999.0, 1_000_000.0, 4_000_000.0), "near enough: no row");
        assertEquals(1, PilotHudLayer.farOut(10.0, 64.0, -1_000_000.0, 1_000_000.0, 4_000_000.0), "the note, from either side of the centre");
        assertEquals(1, PilotHudLayer.farOut(3_000_000.0, 64.0, 3_000_000.0, 1_000_000.0, 4_000_000.0),
                "each coordinate is rounded alone: two at 3,000,000 are not past 4,000,000");
        assertEquals(2, PilotHudLayer.farOut(-4_000_000.0, 64.0, 0.0, 1_000_000.0, 4_000_000.0), "the warning");
        assertEquals(0, PilotHudLayer.farOut(9_000_000.0, 64.0, 0.0, 0.0, 0.0), "both limits at 0: switched off");
        assertEquals(2, PilotHudLayer.farOut(9_000_000.0, 64.0, 0.0, 0.0, 4_000_000.0), "the warning alone");
        assertEquals(1, PilotHudLayer.farOut(9_000_000.0, 64.0, 0.0, 1_000_000.0, 0.0), "the note alone");
    }

    @Test
    void aBlackHoleRowShowsInItsReachAndTurnsRedPastNoReturn() {
        // A medium black hole: edge 24, reach 480, and the pull a starter Drone's 12 blocks a second squared just escapes at 72.
        double gm = com.voidreclaimer.space.OrbitMath.strength(24.0);
        double drone = BlackHoleHudLine.noReturn(gm, 12.0, 24.0, 480.0);
        assertEquals(72.0, drone, 1.0e-9);
        assertEquals(0, PilotHudLayer.blackHole(500.0, 0.0, 0.0, 0.0), "no black hole near: no row");
        assertEquals(0, PilotHudLayer.blackHole(481.0, 24.0, 480.0, drone), "past its reach: no row");
        assertEquals(1, PilotHudLayer.blackHole(480.0, 24.0, 480.0, drone), "at its reach: the row");
        assertEquals(1, PilotHudLayer.blackHole(72.1, 24.0, 480.0, drone), "just outside a Drone's three edge radii: amber");
        assertEquals(2, PilotHudLayer.blackHole(72.0, 24.0, 480.0, drone), "three edge radii, where a starter Drone no longer gets away: red");
        assertEquals(2, PilotHudLayer.blackHole(10.0, 24.0, 480.0, drone), "inside the edge: red");
        // The vessel's own point: four times the thrust gets out from half as far, a weak one turns red far out.
        double strong = BlackHoleHudLine.noReturn(gm, 48.0, 24.0, 480.0);
        assertEquals(36.0, strong, 1.0e-9);
        assertEquals(1, PilotHudLayer.blackHole(60.0, 24.0, 480.0, strong), "inside a Drone's point, outside a strong vessel's: amber");
        assertEquals(2, PilotHudLayer.blackHole(36.0, 24.0, 480.0, strong), "at the strong vessel's own point: red");
        double weak = BlackHoleHudLine.noReturn(gm, 0.75, 24.0, 480.0);
        assertEquals(288.0, weak, 1.0e-9);
        assertEquals(2, PilotHudLayer.blackHole(200.0, 24.0, 480.0, weak), "a weak vessel is past its point far out: red");
        assertEquals(2, PilotHudLayer.blackHole(470.0, 24.0, 480.0, BlackHoleHudLine.noReturn(gm, 0.0, 24.0, 480.0)),
                "no working thrust: red anywhere in the reach");
    }

    @Test
    void aSupplyRunsLowUnderItsShare() {
        assertTrue(PilotHudLayer.runningLow(3000, 16000, 0.25));
        assertFalse(PilotHudLayer.runningLow(4000, 16000, 0.25), "a quarter is not under a quarter");
        assertFalse(PilotHudLayer.runningLow(16000, 16000, 0.25));
    }

    @Test
    void aDrySupplyIsNotLowItIsGone() {
        assertFalse(PilotHudLayer.runningLow(0, 16000, 0.25));
    }

    @Test
    void aShareOfNothingNeverWarns() {
        assertFalse(PilotHudLayer.runningLow(1, 16000, 0.0));
    }

    @Test
    void aSupplysShareRoundsDownButNeverToNothingOrFull() {
        assertEquals(19, PilotHudLayer.percent(3100, 16000), "19.4% shows 19");
        assertEquals(1, PilotHudLayer.percent(1, 16000), "a drop left is not empty");
        assertEquals(99, PilotHudLayer.percent(15999, 16000), "not quite full is not 100");
        assertEquals(100, PilotHudLayer.percent(16000, 16000));
        assertEquals(0, PilotHudLayer.percent(0, 16000));
        assertEquals(0, PilotHudLayer.percent(5, 0), "a tank of nothing");
    }

    @Test
    void anAxisRowBreaksBetweenItsGroupsIntoAsFewRowsAsFit() {
        int[] turn = {40, 46, 37};
        assertEquals(List.of("0-1", "1-2", "2-3"), spans(PilotHudLayer.rows(turn, 7, 62)), "one group a row on the smallest GUI");
        assertEquals(List.of("0-2", "2-3"), spans(PilotHudLayer.rows(turn, 7, 93)), "two fit with the gap between them");
        assertEquals(List.of("0-1", "1-3"), spans(PilotHudLayer.rows(turn, 7, 92)), "a pixel short, the first stands alone");
        assertEquals(List.of("0-3"), spans(PilotHudLayer.rows(turn, 7, 137)), "the whole row when it fits exactly");
        assertEquals(List.of("0-1", "1-2"), spans(PilotHudLayer.rows(new int[] {80, 10}, 7, 62)), "a group too wide has a row of its own");
        assertEquals(List.of(), spans(PilotHudLayer.rows(new int[0], 7, 62)));
    }

    @Test
    void aGroupIsLitByItsWays() {
        assertEquals(PilotHudLayer.colour(1, 1), PilotHudLayer.colour(0.5, 1), "both ways covered: lit");
        assertNotEquals(PilotHudLayer.colour(1, 1), PilotHudLayer.colour(0, 1), "one way only: not fully lit");
        assertNotEquals(PilotHudLayer.colour(0, 1), PilotHudLayer.colour(0, 0), "partly lit is not dim");
        assertEquals(PilotHudLayer.colour(0, 0.2), PilotHudLayer.colour(0.2, 0.2), "a weak push both ways is partly lit");
    }

    @Test
    void everyWayHasAWordAndEachOnce() {
        for (PilotHudLayer.Group[] groups : new PilotHudLayer.Group[][] {PilotHudLayer.MOVE, PilotHudLayer.TURN, PilotHudLayer.MOVE_SHORT, PilotHudLayer.TURN_SHORT}) {
            java.util.Set<Integer> axes = new java.util.TreeSet<>();
            for (PilotHudLayer.Group group : groups) {
                assertEquals(Math.max(1, group.letters().length), group.axes().length, group.texts() + ": a letter a way, or the word for one");
                for (int axis : group.axes()) {
                    assertTrue(axes.add(axis), group.texts() + " shows way " + axis + " twice");
                }
            }
            assertEquals(java.util.Set.of(0, 1, 2, 3, 4, 5), axes, "all six ways of the readout show");
        }
    }

    private static List<String> spans(List<int[]> rows) {
        return rows.stream().map(r -> r[0] + "-" + r[1]).toList();
    }

    @Test
    void theVesselRowNamesTheVesselOrTheStationHoldingIt() {
        assertEquals(List.of("Kestrel"), texts(PilotHudLayer.vesselForms(readout("Kestrel", false, ""))));
        assertEquals(List.of("hud.void_reclaimer.pilot.vessel_unnamed"), texts(PilotHudLayer.vesselForms(readout(" ", false, ""))));
        // Docked, the station's name, falling back to the word alone where it does not fit; never the vessel's own name.
        assertEquals(List.of("hud.void_reclaimer.pilot.docked(Test Station)", "hud.void_reclaimer.pilot.docked.short"),
                texts(PilotHudLayer.vesselForms(readout("Kestrel", true, "Test Station"))));
        assertEquals(List.of("hud.void_reclaimer.pilot.docked.short"), texts(PilotHudLayer.vesselForms(readout("Kestrel", true, ""))));
    }

    @Test
    void theSpeedRowSaysWhenTheHelmsCapHoldsTheShip() {
        assertEquals(List.of("hud.void_reclaimer.speed(98.5)"), texts(PilotHudLayer.speedForms(moving(98.5, 100))), "more than the ramp under the cap");
        assertEquals(List.of("hud.void_reclaimer.pilot.at_cap(99.2)", "hud.void_reclaimer.pilot.at_cap.short(99.2)"),
                texts(PilotHudLayer.speedForms(moving(99.2, 100))), "within the last block a second, where the keys ease off");
        assertEquals(List.of("hud.void_reclaimer.pilot.at_cap(103.0)", "hud.void_reclaimer.pilot.at_cap.short(103.0)"),
                texts(PilotHudLayer.speedForms(moving(103, 100))), "over it, being slowed");
        assertEquals(List.of("hud.void_reclaimer.speed(103.0)"), texts(PilotHudLayer.speedForms(moving(103, 0))), "no cap sent, none shown");
    }

    /** L88: matched with another vessel, the speed row names it, then says the word, then the speed alone; the cap's warning comes first. */
    @Test
    void theSpeedRowSaysWhichVesselTheHelmMatches() {
        assertEquals(List.of("hud.void_reclaimer.pilot.matched(12.0,Freighter)", "hud.void_reclaimer.pilot.matched.short(12.0)",
                "hud.void_reclaimer.speed(12.0)"), texts(PilotHudLayer.speedForms(matched(12, 100, "Freighter"))));
        assertEquals(List.of("hud.void_reclaimer.pilot.matched.short(12.0)", "hud.void_reclaimer.speed(12.0)"),
                texts(PilotHudLayer.speedForms(matched(12, 100, ""))), "a vessel with no name: the word alone");
        assertEquals(List.of("hud.void_reclaimer.speed(12.0)"), texts(PilotHudLayer.speedForms(matched(12, 100, null))), "matching none");
        assertEquals(List.of("hud.void_reclaimer.pilot.at_cap(99.5)", "hud.void_reclaimer.pilot.at_cap.short(99.5)"),
                texts(PilotHudLayer.speedForms(matched(99.5, 100, "Freighter"))), "at the cap, the cap's row");
    }

    /** L88: with the parking hold on, the leave row says the vessel holds still once the pilot is up; off, it is as before. */
    @Test
    void theLeaveRowSaysWhenTheParkingHoldIsOn() {
        assertEquals(List.of("hud.void_reclaimer.pilot.leave_parked(BACKSPACE)", "hud.void_reclaimer.pilot.leave_parked.short(BACKSPACE)",
                "hud.void_reclaimer.pilot.leave.short(BACKSPACE)"), texts(PilotHudLayer.leaveForms("BACKSPACE", true)));
        assertEquals(List.of("hud.void_reclaimer.pilot.leave(BACKSPACE)", "hud.void_reclaimer.pilot.leave.short(BACKSPACE)"),
                texts(PilotHudLayer.leaveForms("BACKSPACE", false)));
    }

    private static HelmBlockEntity.Readout matched(double speed, double cap, String vessel) {
        return new HelmBlockEntity.Readout(true, 1, new double[6], new double[6], 0, 0, 0, 0, new double[] {0, speed, 0}, new double[3],
                Attitude.LEVEL, "", false, "", null, cap, 0.0, 0.0, 0.0, vessel, false);
    }

    private static HelmBlockEntity.Readout moving(double speed, double cap) {
        return new HelmBlockEntity.Readout(true, 1, new double[6], new double[6], 0, 0, 0, 0, new double[] {0, speed, 0}, new double[3],
                Attitude.LEVEL, "", false, "", null, cap, 0.0, 0.0, 0.0);
    }

    /** The hull row (n1118c-hud-ship-g) warns from 70% of the vessel's limit and is critical at it; nothing with wear off or off a ship. */
    @Test
    void theHullRowWarnsAsTheVesselsLoadNearsItsLimit() {
        assertEquals(GForceWarning.NONE, PilotHudLayer.hullLevel(loaded(true, 3.4, 5.0)), "under 70% of the limit");
        assertEquals(GForceWarning.CAUTION, PilotHudLayer.hullLevel(loaded(true, 3.5, 5.0)), "at 70%");
        assertEquals(GForceWarning.CAUTION, PilotHudLayer.hullLevel(loaded(true, 4.9, 5.0)));
        assertEquals(GForceWarning.CRITICAL, PilotHudLayer.hullLevel(loaded(true, 5.0, 5.0)), "at the limit, where the blocks wear");
        assertEquals(GForceWarning.CRITICAL, PilotHudLayer.hullLevel(loaded(true, 12.0, 5.0)));
        assertEquals(GForceWarning.NONE, PilotHudLayer.hullLevel(loaded(true, 12.0, 0.0)), "G-force wear off: no limit sent");
        assertEquals(GForceWarning.NONE, PilotHudLayer.hullLevel(loaded(false, 12.0, 5.0)), "off a ship");
        assertEquals(GForceWarning.NONE, PilotHudLayer.hullLevel(HelmBlockEntity.Readout.EMPTY));
    }

    private static HelmBlockEntity.Readout loaded(boolean onShip, double load, double limit) {
        return new HelmBlockEntity.Readout(onShip, 1, new double[6], new double[6], 0, 0, 0, 0, new double[3], new double[3],
                Attitude.LEVEL, "", false, "", null, 0.0, 0.0, load, limit);
    }

    @Test
    void aRowOverTheAttitudeBoxHasTheWidestRowsRoomAndStaysOnTheScreen() {
        int cx = 200;
        assertEquals(88, PilotHudLayer.rowRoom(cx, 88));
        // Near the screen's left the rows start at its edge, and the room is what is left of it.
        assertEquals(30 + PilotHudLayer.ATTITUDE_HALF + 1 - HudSlots.EDGE, PilotHudLayer.rowRoom(30, 88));
    }

    private static HelmBlockEntity.Readout readout(String vessel, boolean docked, String dockedTo) {
        return new HelmBlockEntity.Readout(true, 0, new double[6], new double[6], 0, 0, 0, 0, new double[3], new double[3], Attitude.LEVEL,
                vessel, docked, dockedTo, null, 0.0, 0.0, 0.0, 0.0);
    }

    /** A literal's text, or a translation's key with its arguments in brackets. */
    private static List<String> texts(List<Component> forms) {
        return forms.stream().map(c -> c.getContents() instanceof TranslatableContents t
                ? t.getKey() + (t.getArgs().length == 0 ? "" : "(" + String.join(",", java.util.Arrays.stream(t.getArgs()).map(String::valueOf).toList()) + ")")
                : ((PlainTextContents) c.getContents()).text()).toList();
    }
}
