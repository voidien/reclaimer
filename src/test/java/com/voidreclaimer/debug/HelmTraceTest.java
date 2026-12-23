package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.ship.ThrustAllocator;
import com.voidreclaimer.ship.ThrustAllocator.Frame;
import com.voidreclaimer.ship.ThrustAllocator.Thruster;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class HelmTraceTest {
    /** A pulse of asking on yaw, and a ship whose spin rises {@code delay} ticks after each tick of it. */
    private static HelmTrace shipLaggingBy(int delay) {
        HelmTrace trace = new HelmTrace();
        double[] asked = new double[40];
        for (int i = 8; i < 14; i++) {
            asked[i] = 1.0;
        }
        double spin = 0;
        for (int i = 0; i < 40; i++) {
            spin += i >= delay ? asked[i - delay] * 10.0 : 0.0;
            trace.record(new HelmTrace.Sample(0f, 0f, new double[] {0, asked[i], 0}, new double[] {0, spin, 0}));
        }
        return trace;
    }

    @Test
    void itFindsHowLongTheShipTakesToAnswer() {
        assertEquals(1, shipLaggingBy(1).lag());
        assertEquals(2, shipLaggingBy(2).lag());
        assertEquals(4, shipLaggingBy(4).lag());
    }

    @Test
    void aStillShipHasNoLagToMeasure() {
        HelmTrace trace = new HelmTrace();
        trace.record(new HelmTrace.Sample(0f, 0f, new double[] {0, 1, 0}, new double[] {0, 0, 0}));
        assertEquals(-1, trace.lag());
    }

    @Test
    void theLinesSayWhatWasAskedAndWhatHappened() {
        HelmTrace trace = shipLaggingBy(2);
        trace.setup(new double[] {90, 120, 400}, java.util.List.of(), "mouse");
        String text = String.join("\n", trace.lines(0));
        assertTrue(text.contains("Steering: mouse"), text);
        assertTrue(text.contains("yaw 120"), text);
        assertTrue(text.contains("about 2 ticks"), text);
    }

    @Test
    void theCapLineSaysWhatTheCapDidFromItsNumbers() {
        assertEquals("Cap 40.0 b/s, this tick: speed 12.30, below the cap", HelmTrace.capLine(40, 12.3, 1, 0, true, 0.5, true, true, 0.2, true));
        assertEquals("Cap 40.0 b/s, this tick: speed 0.00, below the cap", HelmTrace.capLine(40, 0, 50, 0, true, 1, true, false, 1, true),
                "a still ship is below any cap");
        assertEquals("Cap 40.0 b/s, last tick: speed 39.80, keys' share 0.42, turn held: the thruster most along the drift keeps 0.200 of its turn",
                HelmTrace.capLine(40, 39.8, 1, 1, true, 0.42, true, true, 0.2, true));
        assertEquals("Cap 40.0 b/s, this tick: speed 40.10, no keys, turn let through: no brake", HelmTrace.capLine(40, 40.1, 1, 0, false, 1, true, false, 1, false));
        assertEquals("Cap 40.0 b/s, this tick: speed 40.00, keys' share 1.00, turn not held: it adds no speed",
                HelmTrace.capLine(40, 40, 1, 0, true, 1, true, false, 1, true));
        assertEquals("Cap 40.0 b/s, this tick: speed 40.00, no keys, no turn asked", HelmTrace.capLine(40, 40, 1, 0, false, 1, false, false, 1, true));
        assertEquals("Cap 40.0 b/s, this tick: speed 40.00, no keys, no turn asked, no brake against the drift",
                HelmTrace.capLine(40, 40, 1, 0, false, 1, false, false, 1, false));
        assertEquals("Cap 40.0 b/s, stale, 312 ticks ago: speed 40.00, no keys, no turn asked", HelmTrace.capLine(40, 40, 1, 312, false, 1, false, false, 1, true));
    }

    @Test
    void theLineSaysHowOldItsSampleIs() {
        assertEquals("this tick", HelmTrace.when(0));
        assertEquals("last tick", HelmTrace.when(1));
        assertEquals("stale, 2 ticks ago", HelmTrace.when(2));
        // A Helm that stopped flying (parked, resting, docked, or its ship lost its mass) keeps its last sample: read later it says so.
        HelmTrace trace = new HelmTrace();
        trace.cap(engines(1), FRAME, new Vector3d(), YAW_RIGHT, List.of(), new Vector3d(0, 0, -100), 100, 1, 5_000);
        assertTrue(trace.capLine(5_000).startsWith("Cap 100.0 b/s, this tick: "), trace.capLine(5_000));
        assertTrue(trace.capLine(5_001).startsWith("Cap 100.0 b/s, last tick: "), trace.capLine(5_001));
        assertTrue(trace.capLine(5_600).startsWith("Cap 100.0 b/s, stale, 600 ticks ago: "), trace.capLine(5_600));
        assertTrue(String.join("\n", trace.lines(5_600)).contains("stale, 600 ticks ago"), "debug helm prints the age");
    }

    private static final Frame FRAME = new Frame(new Vector3d(0, 0, -1), new Vector3d(1, 0, 0), new Vector3d(0, 1, 0), new Vector3d(0, 0, 0));
    private static final Vector3d YAW_RIGHT = new Vector3d(0, -1, 0);
    private static final Vector3d AHEAD = new Vector3d(0, 0, -100);

    /** Two stern engines either side of the middle pushing forward, and a bow engine pushing back when {@code brake} is not 0. */
    private static List<Thruster> engines(double brake) {
        return List.of(new Thruster(new Vector3d(2, 0, 3), ThrustAllocator.unit(0, 0, -1), 10), new Thruster(new Vector3d(-2, 0, 3), ThrustAllocator.unit(0, 0, -1), 10),
                new Thruster(new Vector3d(0, 0, -3), ThrustAllocator.unit(0, 0, 1), brake));
    }

    /** {@link #engines} with a jet each way across, at the centre of mass and of force 1: their push across the drift is the keys' own. */
    private static List<Thruster> enginesAndJets() {
        List<Thruster> model = new ArrayList<>(engines(1));
        model.add(new Thruster(new Vector3d(), ThrustAllocator.unit(1, 0, 0), 1));
        model.add(new Thruster(new Vector3d(), ThrustAllocator.unit(-1, 0, 0), 1));
        return model;
    }

    /** {@link #engines} with angled side jets that push forward as they push across, a weak bow brake, a nose jet and a lift jet. */
    private static List<Thruster> angled() {
        return List.of(new Thruster(new Vector3d(2, 0, 3), ThrustAllocator.unit(0, 0, -1), 10), new Thruster(new Vector3d(-2, 0, 3), ThrustAllocator.unit(0, 0, -1), 10),
                new Thruster(new Vector3d(0, 0, -3), ThrustAllocator.unit(0, 0, 1), 4), new Thruster(new Vector3d(1, 0, 0), ThrustAllocator.unit(1, 0, -1), 3),
                new Thruster(new Vector3d(-1, 0, 0), ThrustAllocator.unit(-1, 0, -1), 3), new Thruster(new Vector3d(0, 0, -2), ThrustAllocator.unit(1, 0, 0), 2),
                new Thruster(new Vector3d(0, 0, 2), ThrustAllocator.unit(0, 1, 0), 2));
    }

    @Test
    void theCapLineWorksTheCapOutAgainFromWhatTheHelmGaveIt() {
        HelmTrace trace = new HelmTrace();
        assertTrue(trace.capLine(0).contains("has not flown"), trace.capLine(0));
        assertTrue(String.join("\n", trace.lines(0)).contains("has not flown"), "debug helm prints the cap line with nothing steered");
        // At the cap, a yaw right could only come from the port engine, which pushes along the drift: with a bow engine to brake, it is held,
        // the cut going no further than to the allocator's dead zone (0.05 of the turn's whole throttle), where it is shut.
        trace.cap(engines(1), FRAME, new Vector3d(), YAW_RIGHT, List.of(), AHEAD, 100, 1, 0);
        assertEquals("Cap 100.0 b/s, this tick: speed 100.00, no keys, turn held: the thruster most along the drift keeps 0.050 of its turn", trace.capLine(0));
        // The same with the bow engine dry: nothing could slow the ship, so the turn is let through.
        trace.cap(engines(0), FRAME, new Vector3d(), YAW_RIGHT, List.of(), AHEAD, 100, 1, 0);
        assertTrue(trace.capLine(0).endsWith("turn let through: no brake"), trace.capLine(0));
        // The forward key at the cap, no turn: the keys could only add speed, so none of their push is let through.
        trace.cap(engines(1), FRAME, new Vector3d(0, 0, -1), new Vector3d(), List.of(), AHEAD, 100, 1, 0);
        assertEquals("Cap 100.0 b/s, this tick: speed 100.00, keys' share 0.00, no turn asked", trace.capLine(0));
        // The back key at the cap is a brake, and the cap leaves it whole.
        trace.cap(engines(1), FRAME, new Vector3d(0, 0, 1), new Vector3d(), List.of(), AHEAD, 100, 1, 0);
        assertEquals("Cap 100.0 b/s, this tick: speed 100.00, keys' share 1.00, no turn asked", trace.capLine(0));
        // Well under the cap nothing applies.
        trace.cap(engines(1), FRAME, new Vector3d(0, 0, -1), YAW_RIGHT, List.of(), new Vector3d(0, 0, -50), 100, 1, 0);
        assertEquals("Cap 100.0 b/s, this tick: speed 50.00, below the cap", trace.capLine(0));
        // The vectors are copied: the Helm's own changing after the tick does not change the line.
        Vector3d velocity = new Vector3d(0, 0, -100);
        trace.cap(engines(1), FRAME, new Vector3d(), YAW_RIGHT, List.of(), velocity, 100, 1, 0);
        velocity.set(0, 0, -10);
        assertTrue(trace.capLine(0).contains("turn held"), trace.capLine(0));
    }

    @Test
    void theCapLineAgreesWithWhatTheCapDid() {
        // Turn held exactly when capped set the port engine below what the turn alone opens it to.
        HelmTrace trace = new HelmTrace();
        double[] free = ThrustAllocator.throttles(engines(1), FRAME, new Vector3d(), YAW_RIGHT);
        double[] capped = ThrustAllocator.capped(engines(1), FRAME, new Vector3d(), YAW_RIGHT, List.of(), AHEAD, 100, 1);
        trace.cap(engines(1), FRAME, new Vector3d(), YAW_RIGHT, List.of(), AHEAD, 100, 1, 0);
        assertTrue(capped[1] < free[1], "the cap held the port engine back: " + capped[1] + " against " + free[1]);
        assertTrue(trace.capLine(0).contains("turn held"), trace.capLine(0));
        // Let through exactly when capped set what the turn alone asks.
        double[] freeDry = ThrustAllocator.throttles(engines(0), FRAME, new Vector3d(), YAW_RIGHT);
        double[] letThrough = ThrustAllocator.capped(engines(0), FRAME, new Vector3d(), YAW_RIGHT, List.of(), AHEAD, 100, 1);
        trace.cap(engines(0), FRAME, new Vector3d(), YAW_RIGHT, List.of(), AHEAD, 100, 1, 0);
        assertArrayEquals(freeDry, letThrough, 1e-9, "with no brake the cap sets what the turn alone asks");
        assertTrue(trace.capLine(0).endsWith("turn let through: no brake"), trace.capLine(0));
        assertTrue(!trace.capLine(0).contains("turn held"), trace.capLine(0));
        // A diagonal key at the cap: the keys' share in the line is the force capped's throttles give across the drift over the key's length.
        for (Vector3d key : List.of(new Vector3d(1, 0, -1).normalize(), new Vector3d(-0.6, 0, -0.8), new Vector3d(0.3, 0, 0), new Vector3d(1, 0, -2).normalize(0.5))) {
            double[] set = ThrustAllocator.capped(enginesAndJets(), FRAME, key, new Vector3d(), List.of(), AHEAD, 100, 1);
            Vector3d force = new Vector3d();
            for (int i = 0; i < set.length; i++) {
                force.fma(set[i] * enginesAndJets().get(i).maxForce(), enginesAndJets().get(i).push());
            }
            Vector3d drift = new Vector3d(AHEAD).normalize();
            Vector3d across = new Vector3d(force).fma(-force.dot(drift), drift);
            trace.cap(enginesAndJets(), FRAME, key, new Vector3d(), List.of(), AHEAD, 100, 1, 0);
            Matcher share = Pattern.compile("keys' share (\\d+\\.\\d+)").matcher(trace.capLine(0));
            assertTrue(share.find(), trace.capLine(0));
            assertEquals(across.length() / key.length(), Double.parseDouble(share.group(1)), 0.005 + 1e-9, key + ": " + trace.capLine(0));
        }
    }

    /**
     * What the line is worked out from, put back through the allocator, is what capped set: so the line's steps keep capped's order. Over
     * models, keys, turns, holds and speeds at, near and over the cap, and a drift at an angle.
     */
    @Test
    void theLinesReadingIsWhatCappedSet() {
        List<Vector3d> keys = List.of(new Vector3d(), new Vector3d(0, 0, -1), new Vector3d(1, 0, -1).normalize(), new Vector3d(1, 0, 0), new Vector3d(0, 0, 1),
                new Vector3d(0, 1, -1).normalize(), new Vector3d(-1, 0, -1).normalize(0.6));
        List<Vector3d> turns = List.of(new Vector3d(), YAW_RIGHT, new Vector3d(0, 1, 0), new Vector3d(1, 0, 0), new Vector3d(0.4, -0.7, 0.2));
        List<Vector3d> velocities = List.of(AHEAD, new Vector3d(0, 0, -99.5), new Vector3d(0, 0, -103), new Vector3d(30, 0, -95.4), new Vector3d(-20, 10, -98));
        int held = 0;
        int shared = 0;
        int cases = 0;
        for (List<Thruster> model : List.of(engines(1), engines(0), enginesAndJets(), angled())) {
            for (Vector3d velocity : velocities) {
                List<List<Vector3d>> holdSets = List.of(List.of(), List.of(ThrustAllocator.overCap(velocity, 100, 1)), List.of(new Vector3d(0, 0, 0.3), new Vector3d(0.2, 0, 0)));
                for (List<Vector3d> holds : holdSets) {
                    for (Vector3d key : keys) {
                        for (Vector3d turn : turns) {
                            HelmTrace trace = new HelmTrace();
                            trace.cap(model, FRAME, key, turn, holds, velocity, 100, 1, 0);
                            HelmTrace.CapReading reading = trace.capReading();
                            double[] want = ThrustAllocator.capped(model, FRAME, key, turn, holds, velocity, 100, 1);
                            double[] got = ThrustAllocator.throttles(model, FRAME, reading.keys(), turn, reading.held());
                            for (int i = 0; i < got.length; i++) {
                                got[i] = Math.max(got[i], reading.others()[i]);
                            }
                            assertArrayEquals(want, got, 1e-9, "model " + model.size() + ", velocity " + velocity + ", holds " + holds + ", key " + key + ", turn " + turn);
                            held += reading.held().cut() > 0.0 ? 1 : 0;
                            shared += key.lengthSquared() > 0.0 && reading.keys().length() < key.length() - 1e-6 ? 1 : 0;
                            cases++;
                        }
                    }
                }
            }
        }
        // The cases reach both of the cap's steps, not only the easy ends.
        assertTrue(held > 20, held + " of " + cases + " held the turn");
        assertTrue(shared > 20, shared + " of " + cases + " cut the keys");
    }
}
