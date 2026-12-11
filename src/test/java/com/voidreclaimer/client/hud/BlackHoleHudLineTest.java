package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.blackhole.VesselStanding;
import com.voidreclaimer.space.OrbitMath;
import com.voidreclaimer.space.OrbitReadout;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** A flying body's black hole row (black holes Phase 2): where its own point of no return is, and which row shows where. */
class BlackHoleHudLineTest {
    private static final double EDGE = 24;
    private static final double GM = OrbitMath.strength(EDGE);
    private static final double REACH = OrbitMath.REACH * EDGE;

    @Test
    void theRowTurnsRedAtTheBodysOwnPointOfNoReturn() {
        double drone = BlackHoleHudLine.noReturn(GM, OrbitMath.ESCAPE_THRUST, EDGE, REACH);
        assertEquals(3 * EDGE, drone, 1e-9);
        double stronger = BlackHoleHudLine.noReturn(GM, 2 * OrbitMath.ESCAPE_THRUST, EDGE, REACH);
        assertEquals(2.121 * EDGE, stronger, 0.01 * EDGE);
        assertEquals(1, BlackHoleHudLine.state(drone + 0.1, EDGE, REACH, drone), "outside its point a body can still get away");
        assertEquals(2, BlackHoleHudLine.state(drone, EDGE, REACH, drone));
        assertEquals(1, BlackHoleHudLine.state(drone - 1, EDGE, REACH, stronger), "a stronger body is still free at a Drone's point");
        assertEquals(2, BlackHoleHudLine.state(stronger - 1, EDGE, REACH, stronger));
    }

    @Test
    void thePointIsNeverInsideTheEdgeNorPastTheReach() {
        assertEquals(EDGE, BlackHoleHudLine.noReturn(GM, 1e6, EDGE, REACH), 1e-9, "a body strong enough to get out anywhere is still taken at the edge");
        assertEquals(REACH, BlackHoleHudLine.noReturn(GM, 0, EDGE, REACH), 1e-9, "with no thrust it is past the point anywhere the pull is felt");
        assertEquals(2, BlackHoleHudLine.state(REACH, EDGE, REACH, REACH));
    }

    @Test
    void nothingShowsOutOfTheReachOrWithNoBlackHoleNear() {
        assertEquals(0, BlackHoleHudLine.state(REACH + 0.1, EDGE, REACH, 3 * EDGE));
        assertEquals(0, BlackHoleHudLine.state(10, 0, REACH, 3 * EDGE), "none near has an edge of 0, whatever else it says");
    }

    /** The usual inner band, twice the edge: where the server wears a body's parts (known issue L163). */
    private static final double BAND = 2 * EDGE;

    @Test
    void insideTheInnerBandTheRowSaysPartsWear() {
        double strong = BlackHoleHudLine.noReturn(GM, 4 * OrbitMath.ESCAPE_THRUST, EDGE, REACH);
        assertTrue(strong < BAND, "a body with four times a Drone's thrust has its point inside the band, so this tests the band alone");
        assertEquals(3, BlackHoleHudLine.state(1.75 * EDGE, EDGE, BAND, REACH, strong), "in the band, outside the point of no return");
        assertEquals(3, BlackHoleHudLine.state(EDGE + 0.1, EDGE, BAND, REACH, strong), "just outside the edge");
        assertEquals(1, BlackHoleHudLine.state(BAND, EDGE, BAND, REACH, strong), "the band's outer side wears nothing, as OrbitMath.depth has it");
        assertEquals(1, BlackHoleHudLine.state(BAND + 1, EDGE, BAND, REACH, strong), "outside the band, before the point: amber as before");
    }

    @Test
    void theBandWinsOverThePointOfNoReturnWhereBothHold() {
        double drone = BlackHoleHudLine.noReturn(GM, OrbitMath.ESCAPE_THRUST, EDGE, REACH);
        assertTrue(drone > BAND, "a starter Drone's point is outside the band");
        assertEquals(2, BlackHoleHudLine.state(2.5 * EDGE, EDGE, BAND, REACH, drone), "past its point, not yet in the band");
        assertEquals(3, BlackHoleHudLine.state(1.5 * EDGE, EDGE, BAND, REACH, drone), "past its point and in the band: the wear is said");
        double strong = BlackHoleHudLine.noReturn(GM, 4 * OrbitMath.ESCAPE_THRUST, EDGE, REACH);
        assertEquals(3, BlackHoleHudLine.state(strong - 1, EDGE, BAND, REACH, strong), "inside a strong body's point, which lies in the band");
        assertEquals(3, BlackHoleHudLine.state(1.5 * EDGE, EDGE, BAND, REACH, REACH), "with no thrust, in the band");
    }

    @Test
    void noBandIsSaidWhereNoneWearsOrNoBlackHoleIsNear() {
        double drone = BlackHoleHudLine.noReturn(GM, OrbitMath.ESCAPE_THRUST, EDGE, REACH);
        assertEquals(2, BlackHoleHudLine.state(1.5 * EDGE, EDGE, 0, REACH, drone), "a band of 0: the server wears none");
        assertEquals(0, BlackHoleHudLine.state(10, 0, 0, REACH, 3 * EDGE), "none near: an edge and a band of 0");
        assertEquals(0, BlackHoleHudLine.state(10, 0, BAND, REACH, 3 * EDGE), "none near has an edge of 0, whatever band it says");
        assertEquals(2, BlackHoleHudLine.state(1.5 * EDGE, EDGE, REACH, drone), "the pilot's row warns of the band from the vessel's standing");
    }

    @Test
    void theBandRowShowsExactlyWhereTheServerWears() {
        double[] points = {BlackHoleHudLine.noReturn(GM, OrbitMath.ESCAPE_THRUST, EDGE, REACH),
                BlackHoleHudLine.noReturn(GM, 4 * OrbitMath.ESCAPE_THRUST, EDGE, REACH), REACH};
        for (double noReturn : points) {
            for (double d = EDGE; d <= REACH; d += 0.25) {
                assertEquals(OrbitMath.depth(d, EDGE, BAND) > 0, BlackHoleHudLine.state(d, EDGE, BAND, REACH, noReturn) == 3,
                        "at " + d + " b, its point at " + noReturn + " b, the row and the wear disagree");
            }
            assertEquals(OrbitMath.depth(BAND, EDGE, BAND) > 0, BlackHoleHudLine.state(BAND, EDGE, BAND, REACH, noReturn) == 3, "at the band");
        }
    }

    @Test
    void inTheBandTheRowSaysPartsWearAndKeepsThePointWhileOutsideIt() {
        double strong = BlackHoleHudLine.noReturn(GM, 4 * OrbitMath.ESCAPE_THRUST, EDGE, REACH);
        double at = strong + 10;
        assertTrue(at < BAND, "10 b outside a strong body's point is in the band");
        java.util.List<net.minecraft.network.chat.Component> outside = BlackHoleHudLine.forms(3, at, EDGE, strong);
        assertArrayEquals(new String[] {"hud.void_reclaimer.black_hole_band_return", "hud.void_reclaimer.black_hole_band",
                "hud.void_reclaimer.black_hole_band.mid", "hud.void_reclaimer.black_hole_band.short", "hud.void_reclaimer.black_hole_band.tiny"},
                keys(outside));
        assertArrayEquals(new Object[] {PilotHudLayer.compact(at - EDGE), PilotHudLayer.compact(10)}, contents(outside.get(0)).getArgs(),
                "the widest form keeps the distance to the edge and to the point of no return");
        double drone = BlackHoleHudLine.noReturn(GM, OrbitMath.ESCAPE_THRUST, EDGE, REACH);
        assertArrayEquals(new String[] {"hud.void_reclaimer.black_hole_band", "hud.void_reclaimer.black_hole_band.mid",
                "hud.void_reclaimer.black_hole_band.short", "hud.void_reclaimer.black_hole_band.tiny"}, keys(BlackHoleHudLine.forms(3, 1.5 * EDGE, EDGE, drone)),
                "past its point there is no distance to it to keep");
        assertArrayEquals(new String[] {"hud.void_reclaimer.black_hole_past", "hud.void_reclaimer.black_hole_past.mid",
                "hud.void_reclaimer.black_hole_past.short", "hud.void_reclaimer.black_hole.tiny"}, keys(BlackHoleHudLine.forms(2, 2.5 * EDGE, EDGE, drone)));
        assertArrayEquals(new String[] {"hud.void_reclaimer.black_hole", "hud.void_reclaimer.black_hole.mid",
                "hud.void_reclaimer.black_hole.short", "hud.void_reclaimer.black_hole.tiny"}, keys(BlackHoleHudLine.forms(1, 4 * EDGE, EDGE, drone)));
    }

    /**
     * In the warning band the row reads without its colour (the style guide's shapes, as the G-force meter beside it): ▲ in the reach, ■
     * at or past the body's point of no return and in the inner band, before every form.
     */
    @Test
    void theRowIsMarkedCautionInTheReachAndCriticalPastThePoint() {
        double drone = BlackHoleHudLine.noReturn(GM, OrbitMath.ESCAPE_THRUST, EDGE, REACH);
        for (int state = 1; state <= 3; state++) {
            String mark = state == 1 ? "▲ " : "■ ";
            for (net.minecraft.network.chat.Component form : BlackHoleHudLine.forms(state, 1.5 * EDGE, EDGE, drone)) {
                net.minecraft.network.chat.Component marked = BlackHoleHudLine.marked(state, form);
                assertEquals(mark, ((net.minecraft.network.chat.contents.PlainTextContents) marked.getContents()).text(),
                        "state " + state + " is marked " + mark);
                assertEquals(form, marked.getSiblings().get(0), "the words follow the mark");
            }
        }
    }

    @Test
    void aBodyTheBandLeavesAloneIsNotToldItWears() {
        assertEquals(BAND, BlackHoleHudLine.band(BAND, false));
        assertEquals(0.0, BlackHoleHudLine.band(BAND, true), "creative and spectating bodies are not worn");
        double drone = BlackHoleHudLine.noReturn(GM, OrbitMath.ESCAPE_THRUST, EDGE, REACH);
        assertEquals(2, BlackHoleHudLine.state(1.5 * EDGE, EDGE, BlackHoleHudLine.band(BAND, true), REACH, drone));
    }

    @Test
    void thePilotsRowTurnsRedWhileThePilotsOwnBodyWears() {
        OrbitReadout orbit = standing(VesselStanding.Standing.ORBIT, 3.44, 5.0, 33.1, true);
        BlackHoleHudLine.PilotRow calm = BlackHoleHudLine.pilotRow(orbit, 1, "96", false);
        BlackHoleHudLine.PilotRow worn = BlackHoleHudLine.pilotRow(orbit, 1, "96", true);
        assertFalse(calm.warns(), "a vessel in orbit, its pilot clear of the band: amber");
        assertTrue(worn.warns(), "the pilot's own body in the band: red");
        assertEquals(calm.key(), worn.key(), "the words stay the vessel's");
        assertArrayEquals(calm.args(), worn.args());
        assertTrue(BlackHoleHudLine.pilotRow(null, 1, "340", true).warns(), "not yet judged, the body still wears");
        assertTrue(BlackHoleHudLine.pilotRow(null, 2, "40", false).warns(), "red as before past the vessel's point");
        assertTrue(BlackHoleHudLine.inBand(BAND - 0.01, BAND) && !BlackHoleHudLine.inBand(BAND, BAND), "the band's outer side wears nothing");
    }

    private static TranslatableContents contents(net.minecraft.network.chat.Component form) {
        return (TranslatableContents) form.getContents();
    }

    private static String[] keys(java.util.List<net.minecraft.network.chat.Component> forms) {
        return forms.stream().map(form -> contents(form).getKey()).toArray(String[]::new);
    }

    /** A readout 5 r out round a medium black hole (inner band 2 r, reach 20 r). */
    private static OrbitReadout standing(VesselStanding.Standing standing, double closest, double farthest, double lap, boolean bound) {
        return new OrbitReadout(standing, 5.0, closest, farthest, lap, 2.0, 20.0, bound);
    }

    @Test
    void inOrbitThePilotsRowSaysSoWithItsClosestPassAndLap() {
        BlackHoleHudLine.PilotRow row = BlackHoleHudLine.pilotRow(standing(VesselStanding.Standing.ORBIT, 3.44, 5.0, 33.1, true), 2, "96");
        assertEquals("hud.void_reclaimer.pilot.black_hole_orbit", row.key());
        assertEquals("3.4", row.args()[0]);
        TranslatableContents lap = (TranslatableContents) ((net.minecraft.network.chat.Component) row.args()[1]).getContents();
        assertEquals("hud.void_reclaimer.pilot.lap_seconds", lap.getKey());
        assertArrayEquals(new Object[] {33L}, lap.getArgs());
        assertFalse(row.warns(), "an orbit is safe, even inside the vessel's point of no return: amber, not red");
    }

    @Test
    void aLongLapIsInMinutes() {
        TranslatableContents lap = (TranslatableContents) BlackHoleHudLine.lap(150.0).getContents();
        assertEquals("hud.void_reclaimer.pilot.lap_minutes", lap.getKey());
        assertArrayEquals(new Object[] {"2.5"}, lap.getArgs());
        assertEquals("hud.void_reclaimer.pilot.lap_seconds", ((TranslatableContents) BlackHoleHudLine.lap(99.4).getContents()).getKey());
    }

    @Test
    void heldByItsAnchorTheRowSaysSoWithTheEdge() {
        // Held still, its closest pass would be 0 r were it let go: the row says held, not falling.
        BlackHoleHudLine.PilotRow row = BlackHoleHudLine.pilotRow(standing(VesselStanding.Standing.HELD, 0.0, 8.0, 23.5, true), 1, "168");
        assertEquals("hud.void_reclaimer.pilot.black_hole_held", row.key());
        assertArrayEquals(new Object[] {"168"}, row.args());
        assertFalse(row.warns());
        OrbitReadout inside = new OrbitReadout(VesselStanding.Standing.HELD, 1.8, 0.0, 1.8, 3.0, 2.0, 20.0, true);
        assertTrue(BlackHoleHudLine.pilotRow(inside, 2, "19").warns(), "held inside the inner band, its hull blocks break: red");
    }

    @Test
    void neitherWithAClosestPassInTheInnerBandItIsFallingInRed() {
        BlackHoleHudLine.PilotRow row = BlackHoleHudLine.pilotRow(standing(VesselStanding.Standing.NONE, 1.62, 5.0, 20.0, true), 1, "96");
        assertEquals("hud.void_reclaimer.pilot.black_hole_falling", row.key());
        assertArrayEquals(new Object[] {"1.6"}, row.args());
        assertTrue(row.warns(), "a closest pass where hull blocks break warns, outside the point of no return too");
        assertEquals("hud.void_reclaimer.pilot.black_hole_falling", BlackHoleHudLine.pilotRow(
                standing(VesselStanding.Standing.NONE, 1.62, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, false), 1, "96").key(),
                "a pass through the inner band on the way out breaks blocks as well");
    }

    @Test
    void neitherAndClearOfTheInnerBandOrNotYetJudgedTheRowIsTheEdgeAsBefore() {
        BlackHoleHudLine.PilotRow passing = BlackHoleHudLine.pilotRow(standing(VesselStanding.Standing.NONE, 4.0, Double.POSITIVE_INFINITY,
                Double.POSITIVE_INFINITY, false), 1, "96");
        assertEquals("hud.void_reclaimer.pilot.black_hole", passing.key());
        assertArrayEquals(new Object[] {"96"}, passing.args());
        assertFalse(passing.warns());
        BlackHoleHudLine.PilotRow close = BlackHoleHudLine.pilotRow(null, 2, "40");
        assertEquals("hud.void_reclaimer.pilot.black_hole_close", close.key());
        assertTrue(close.warns(), "before its first judged look, at its point of no return it is red as before");
        assertEquals("hud.void_reclaimer.pilot.black_hole", BlackHoleHudLine.pilotRow(null, 1, "340").key());
    }
}
