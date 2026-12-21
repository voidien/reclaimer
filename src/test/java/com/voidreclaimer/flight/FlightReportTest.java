package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** {@code debug flight}'s choice of the cap in force and its words (n1126b-crawl-debug-line, replay finding 69). */
class FlightReportTest {
    private static final double NONE = Double.NaN;

    private static FlightReport.Facts facts(String notFlying, int forward, boolean powered, double bodyTop, double burn, double droneCap, double density,
                                            double penalty, double acceleration, double weight, double support, double pull) {
        return new FlightReport.Facts("Dev", notFlying, forward, 0, 0, false, false, powered, 80f, 100f, true, bodyTop, burn, droneCap, density, penalty,
                acceleration, weight, support, pull, 0.025);
    }

    @Test
    void theBodysOwnTopSpeedIsTheCapOutsideACloud() {
        FlightReport.Top top = FlightReport.top(0.53, 1.0, NONE, 0.0, 0.6);
        assertEquals(10.6, top.perSecond(), 1.0E-9);
        assertEquals("the body's own top speed", top.reason());
    }

    @Test
    void anAfterburnerRaisesItAndAFlownDroneHoldsItDown() {
        FlightReport.Top burning = FlightReport.top(0.5, 1.5, NONE, 0.0, 0.6);
        assertEquals(15.0, burning.perSecond(), 1.0E-9);
        assertTrue(burning.reason().contains("Afterburner"), burning.reason());
        FlightReport.Top drone = FlightReport.top(0.5, 1.5, 0.2, 0.0, 0.6);
        assertEquals(4.0, drone.perSecond(), 1.0E-9);
        assertTrue(drone.reason().contains("drone"), drone.reason());
        FlightReport.Top fastDrone = FlightReport.top(0.5, 1.0, 0.9, 0.0, 0.6);
        assertEquals(10.0, fastDrone.perSecond(), 1.0E-9, "a drone cap above the body's top speed holds nothing down");
        assertEquals("the body's own top speed", fastDrone.reason());
    }

    @Test
    void aDustCloudTakesItsShareOffTheTopSpeedAndNamesItself() {
        FlightReport.Top top = FlightReport.top(0.5, 1.0, NONE, 0.5, 0.9);
        assertEquals(10.0 * (1.0 - 0.45), top.perSecond(), 1.0E-9);
        assertTrue(top.reason().contains("dust cloud") && top.reason().contains("density 0.50") && top.reason().contains("55%"), top.reason());
        assertEquals(0.0, FlightReport.top(0.5, 1.0, NONE, 2.0, 0.9).perSecond(), 1.0E-9, "a cloud that takes more than all of it leaves none");
        assertEquals("the body's own top speed", FlightReport.top(0.5, 1.0, NONE, 0.0, 0.9).reason(), "no cloud, no word of one");
        assertEquals("the body's own top speed", FlightReport.top(0.5, 1.0, NONE, 0.5, 0.0).reason(), "a cloud with no penalty takes nothing");
    }

    @Test
    void theReportSaysWhetherTheBodyFliesAndWhyNot() {
        List<String> flying = FlightReport.describe(facts(null, 1, true, 0.53, 1.0, NONE, 0.0, 0.6, 0.02, 0.0, 0.0, 0.0));
        assertEquals("Dev: flies by thrusters", flying.get(0));
        assertTrue(flying.get(1).contains("forward (W)"), flying.get(1));
        List<String> held = FlightReport.describe(facts("held by a rock or a frame (it walks there; Space lets go)", 0, true, 0.53, 1.0, NONE, 0.0, 0.6, 0.02, 0.0, 0.0, 0.0));
        assertEquals("Dev: does not fly by thrusters: held by a rock or a frame (it walks there; Space lets go)", held.get(0));
        assertTrue(held.get(1).contains("no key held"), held.get(1));
    }

    @Test
    void theReportSaysWhatLeavesLittleToPushWithAndWhatTheTopSpeedIs() {
        List<String> lines = FlightReport.describe(facts(null, 1, false, 0.53, 1.0, NONE, 0.0, 0.6, 0.02, 0.015, 0.015, 0.001));
        assertTrue(lines.get(2).contains("NO POWER"), lines.get(2));
        // 0.02 b/tick2 of thrust against 0.015 held up: 0.005 b/tick2 left, 2.00 b/s2, not the thrust's 8.00 (the weight comes off the thrust).
        assertTrue(lines.get(3).contains("Thrust: 8.00 b/s2 from the thrusters"), lines.get(3));
        assertTrue(lines.get(3).endsWith(": 2.00 b/s2 left to push"), lines.get(3));
        assertTrue(lines.get(3).contains("6.00 b/s2 holding the body up"), lines.get(3));
        assertTrue(lines.get(4).startsWith("Top speed in force: 10.6 b/s, set by the body's own top speed"), lines.get(4));
        assertTrue(lines.get(5).startsWith("Moving at 0.5 b/s"), lines.get(5));
    }

    /**
     * A player's client moves it, so the speed read is its client's last move, never the server's own step of it, which on the ground ends
     * each tick at a tick of gravity (a still Mech on ruined Earth read "Moving at 1.6 b/s", mech-walk-sync); a body the server moves itself
     * (held in a ship's frame) reads the server's speed.
     */
    @Test
    void theSpeedReadIsTheClientsMoveUnlessTheServerMovesTheBody() {
        net.minecraft.world.phys.Vec3 gravityTick = new net.minecraft.world.phys.Vec3(0.0, -0.0784, 0.0);
        net.minecraft.world.phys.Vec3 still = net.minecraft.world.phys.Vec3.ZERO;
        net.minecraft.world.phys.Vec3 walking = new net.minecraft.world.phys.Vec3(0.2, 0.0, -0.1);
        assertEquals(still, FlightReport.seen(false, still, gravityTick), "a body standing still reads still, not the server's gravity tick");
        assertEquals(walking, FlightReport.seen(false, walking, gravityTick), "a walking body reads its client's move");
        assertEquals(walking, FlightReport.seen(true, still, walking), "a held body, which the server moves, reads the server's speed");
    }
}
