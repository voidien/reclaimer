package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Matter spiralling into a black hole: in the disk's plane, always inward, faster inward, its own per black hole, by the Particles option. */
class InfallMotesTest {
    private static final long SEED = InfallMotes.seed(21_500, 100, -41_500);

    @Test
    void aMoteStaysNearTheDisksPlaneAndWithinItsSpan() {
        double[] at = new double[4];
        for (int i = 0; i < 192; i++) {
            for (double seconds = 0; seconds < 120; seconds += 0.37) {
                InfallMotes.at(SEED, i, seconds, at);
                assertTrue(Math.abs(at[2]) <= InfallMotes.SCATTER * at[0] + 1e-12, "mote " + i + " at " + seconds + " s");
                assertTrue(at[0] <= InfallMotes.FROM + 1e-12 && at[0] >= InfallMotes.TO - 1e-12, "radius " + at[0]);
                assertTrue(at[3] >= 0 && at[3] <= 1, "shown " + at[3]);
            }
        }
    }

    @Test
    void overALifeAMoteOnlyFallsInwardFasterAndFasterAndIsGoneBeforeTheEdge() {
        double[] at = new double[4];
        double lastRadius = Double.MAX_VALUE, lastAngle = Double.NaN, lastTurn = 0;
        // From just after a birth, in small steps until just before the next one.
        InfallMotes.at(SEED, 7, 0, at);
        double step = 0.05;
        int steps = 0;
        double seconds = 0;
        // Walk to a birth: where the radius jumps back out.
        double prev = at[0];
        while (true) {
            seconds += step;
            InfallMotes.at(SEED, 7, seconds, at);
            if (at[0] > prev + 1) {
                break;
            }
            prev = at[0];
        }
        while (steps++ < 100_000) {
            seconds += step;
            InfallMotes.at(SEED, 7, seconds, at);
            if (at[0] > lastRadius + 1) {
                break;
            }
            assertTrue(at[0] <= lastRadius, "it grew: " + lastRadius + " to " + at[0]);
            if (!Double.isNaN(lastAngle)) {
                double turn = (at[1] - lastAngle + 4 * Math.PI) % (2 * Math.PI);
                assertTrue(turn > 0 && turn < 1, "it turned " + turn + " in a step");
                assertTrue(turn >= lastTurn - 1e-9, "slower inward: " + lastTurn + " to " + turn);
                lastTurn = turn;
            }
            lastRadius = at[0];
            lastAngle = at[1];
        }
        // Just before the next birth it is at the end of its life, and shows nothing.
        assertTrue(lastRadius < InfallMotes.TO + 0.05, "it ended at " + lastRadius);
        InfallMotes.at(SEED, 7, seconds - step, at);
        assertTrue(at[3] < 0.1, "shown " + at[3] + " at the edge");
    }

    @Test
    void eachBlackHolesMotesAreItsOwnAndTheSameEveryTime() {
        double[] a = new double[4], b = new double[4], other = new double[4];
        InfallMotes.at(SEED, 3, 77.5, a);
        InfallMotes.at(SEED, 3, 77.5, b);
        assertArrayEquals(a, b);
        InfallMotes.at(InfallMotes.seed(41_500, 100, -41_500), 3, 77.5, other);
        assertTrue(a[1] != other[1] || a[0] != other[0]);
    }

    @Test
    void theParticlesOptionSetsHowMany() {
        assertEquals(192, InfallMotes.count(0));
        assertEquals(64, InfallMotes.count(1));
        assertEquals(0, InfallMotes.count(2));
        assertEquals(0, InfallMotes.count(7));
    }

    @Test
    void aMoteReddensAsItNearsTheEdge() {
        assertTrue(InfallMotes.colour(InfallMotes.TO, 1) < InfallMotes.colour(InfallMotes.FROM, 1));
        assertTrue(InfallMotes.colour(InfallMotes.TO, 2) < InfallMotes.colour(InfallMotes.FROM, 2));
        assertTrue(InfallMotes.shows(30));
        assertTrue(!InfallMotes.shows(29));
    }

    @Test
    void aMoteNearingTheCameraFadesOutRatherThanFillingTheView() {
        // Whole while small on screen; from half the cap it fades smoothly, and from the cap it is not drawn at all.
        assertEquals(1, InfallMotes.nearFade(1.5), 1e-9);
        assertEquals(1, InfallMotes.nearFade(InfallMotes.MAX_PIXELS / 2), 1e-9);
        assertEquals(0, InfallMotes.nearFade(InfallMotes.MAX_PIXELS), 1e-9);
        assertEquals(0, InfallMotes.nearFade(400), 1e-9);
        double middle = InfallMotes.nearFade(InfallMotes.MAX_PIXELS * 0.75);
        assertTrue(middle > 0.4 && middle < 0.6, "half way through the fade: " + middle);
        double before = 1;
        for (double px = 0; px <= InfallMotes.MAX_PIXELS + 1; px += 0.25) {
            double now = InfallMotes.nearFade(px);
            assertTrue(now <= before + 1e-12, "never brighter as it grows: " + px);
            before = now;
        }
    }
}
