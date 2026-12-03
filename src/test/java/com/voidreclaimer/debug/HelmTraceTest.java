package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.ship.ThrustAllocator;
import com.voidreclaimer.ship.ThrustAllocator.Frame;
import com.voidreclaimer.ship.ThrustAllocator.Thruster;
import java.util.List;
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
        trace.setup(new double[] {90, 120, 400}, "mouse");
        String text = String.join("\n", trace.lines());
        assertTrue(text.contains("Steering: mouse"), text);
        assertTrue(text.contains("yaw 120"), text);
        assertTrue(text.contains("about 2 ticks"), text);
    }

    @Test
    void theCapLineSaysWhatTheCapDidFromItsNumbers() {
        assertEquals("Cap 40.0 b/s: speed 12.30, below the cap", HelmTrace.capLine(40, 12.3, 1, true, 0.5, true, 3.0, true));
        assertEquals("Cap 40.0 b/s: speed 0.00, below the cap", HelmTrace.capLine(40, 0, 50, true, 1, true, 0, true), "a still ship is below any cap");
        assertEquals("Cap 40.0 b/s: speed 39.80, keys' share 0.42, turn cut 12.5, turn held", HelmTrace.capLine(40, 39.8, 1, true, 0.42, true, 12.5, true));
        assertEquals("Cap 40.0 b/s: speed 40.10, no keys, turn let through: no brake", HelmTrace.capLine(40, 40.1, 1, false, 1, true, 0, false));
        assertEquals("Cap 40.0 b/s: speed 40.00, keys' share 1.00, turn cut 0, turn not held: it adds no speed",
                HelmTrace.capLine(40, 40, 1, true, 1, true, 0, true));
        assertEquals("Cap 40.0 b/s: speed 40.00, no keys, no turn asked", HelmTrace.capLine(40, 40, 1, false, 1, false, 0, true));
        assertEquals("Cap 40.0 b/s: speed 40.00, no keys, no turn asked, no brake against the drift", HelmTrace.capLine(40, 40, 1, false, 1, false, 0, false));
    }

    private static final Frame FRAME = new Frame(new Vector3d(0, 0, -1), new Vector3d(1, 0, 0), new Vector3d(0, 1, 0), new Vector3d(0, 0, 0));
    private static final Vector3d YAW_RIGHT = new Vector3d(0, -1, 0);

    /** Two stern engines either side of the middle pushing forward, and a bow engine pushing back when {@code brake} is not 0. */
    private static List<Thruster> engines(double brake) {
        return List.of(new Thruster(new Vector3d(2, 0, 3), ThrustAllocator.unit(0, 0, -1), 10), new Thruster(new Vector3d(-2, 0, 3), ThrustAllocator.unit(0, 0, -1), 10),
                new Thruster(new Vector3d(0, 0, -3), ThrustAllocator.unit(0, 0, 1), brake));
    }

    @Test
    void theCapLineWorksTheCapOutAgainFromWhatTheHelmGaveIt() {
        HelmTrace trace = new HelmTrace();
        assertTrue(trace.capLine().contains("has not flown"), trace.capLine());
        assertTrue(String.join("\n", trace.lines()).contains("has not flown"), "debug helm prints the cap line with nothing steered");
        // At the cap, a yaw right could only come from the port engine, which pushes along the drift: with a bow engine to brake, it is held.
        Vector3d ahead = new Vector3d(0, 0, -100);
        trace.cap(engines(1), FRAME, new Vector3d(), YAW_RIGHT, List.of(), ahead, 100, 1);
        assertTrue(trace.capLine().endsWith("turn held"), trace.capLine());
        assertTrue(trace.capLine().contains("no keys"), trace.capLine());
        // The same with the bow engine dry: nothing could slow the ship, so the turn is let through.
        trace.cap(engines(0), FRAME, new Vector3d(), YAW_RIGHT, List.of(), ahead, 100, 1);
        assertTrue(trace.capLine().endsWith("turn let through: no brake"), trace.capLine());
        // The forward key at the cap, no turn: the keys could only add speed, so none of their push is let through.
        trace.cap(engines(1), FRAME, new Vector3d(0, 0, -1), new Vector3d(), List.of(), ahead, 100, 1);
        assertEquals("Cap 100.0 b/s: speed 100.00, keys' share 0.00, no turn asked", trace.capLine());
        // The back key at the cap is a brake, and the cap leaves it whole.
        trace.cap(engines(1), FRAME, new Vector3d(0, 0, 1), new Vector3d(), List.of(), ahead, 100, 1);
        assertEquals("Cap 100.0 b/s: speed 100.00, keys' share 1.00, no turn asked", trace.capLine());
        // Well under the cap nothing applies.
        trace.cap(engines(1), FRAME, new Vector3d(0, 0, -1), YAW_RIGHT, List.of(), new Vector3d(0, 0, -50), 100, 1);
        assertEquals("Cap 100.0 b/s: speed 50.00, below the cap", trace.capLine());
        // The vectors are copied: the Helm's own changing after the tick does not change the line.
        Vector3d velocity = new Vector3d(0, 0, -100);
        trace.cap(engines(1), FRAME, new Vector3d(), YAW_RIGHT, List.of(), velocity, 100, 1);
        velocity.set(0, 0, -10);
        assertTrue(trace.capLine().endsWith("turn held"), trace.capLine());
    }

    @Test
    void theCapLineAgreesWithWhatTheCapDid() {
        // The line's turn held says the throttles changed: what capped gives is not what the turn alone asks.
        Vector3d ahead = new Vector3d(0, 0, -100);
        double[] capped = ThrustAllocator.capped(engines(1), FRAME, new Vector3d(), YAW_RIGHT, List.of(), ahead, 100, 1);
        double[] free = ThrustAllocator.throttles(engines(1), FRAME, new Vector3d(), YAW_RIGHT);
        assertTrue(capped[1] < free[1], "the cap held the port engine back: " + capped[1] + " against " + free[1]);
        double[] letThrough = ThrustAllocator.capped(engines(0), FRAME, new Vector3d(), YAW_RIGHT, List.of(), ahead, 100, 1);
        assertEquals(free[1], letThrough[1], 1e-9, "with no brake the turn opens the port engine as it would under the cap");
    }
}
