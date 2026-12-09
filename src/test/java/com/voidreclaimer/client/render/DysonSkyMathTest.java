package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/**
 * The Dyson swarm's constants worked out once ({@link DysonSkyMath}) are the ones the sky drew from its seed every frame before,
 * point by point, so every point keeps its band; a point's place at any time is where the old per-frame way put it, to well under
 * a pixel; and a quad's corners put through the frame once are where putting each corner through it put them.
 */
class DysonSkyMathTest {
    private static final float SKY_RADIUS = 99f;
    /** A pixel at 99 blocks in a 70 degree view 720 pixels high is about 0.17 blocks; this is a twentieth of that. */
    private static final float PLACE_TOLERANCE = 0.01f;

    @Test
    void theConstantsAreTheOnesTheOldPerFrameDrawsGave() {
        // The old drawSwarm, which drew a point's numbers from the seed every frame: radius, phase, size, in that order.
        RandomSource random = RandomSource.create(0xD750_5A3AL);
        for (int i = 0; i < 700; i++) {
            int band = i % 6;
            float radius = 0.16f + 0.05f * band + random.nextFloat() * 0.02f;
            float squash = 0.3f + 0.7f * (band % 3) / 2f;
            float roll = band * 0.55f;
            float phase = random.nextFloat() * Mth.TWO_PI;
            float direction = band % 2 == 0 ? 1f : -0.7f;
            float size = 0.35f + random.nextFloat() * 0.35f;
            String at = "point " + i;
            assertEquals(radius, DysonSkyMath.RADIUS[i], 0f, at + " radius");
            assertEquals(squash, DysonSkyMath.SQUASH[i], 0f, at + " squash");
            assertEquals(roll, DysonSkyMath.ROLL[i], 0f, at + " roll");
            assertEquals(phase, DysonSkyMath.PHASE[i], 0f, at + " phase");
            assertEquals(direction, DysonSkyMath.DIRECTION[i], 0f, at + " direction");
            assertEquals(size, DysonSkyMath.SIZE[i], 0f, at + " size");
        }
        assertEquals(700, DysonSkyMath.MAX_SWARM_POINTS);
    }

    @Test
    void everyPointIsWhereTheOldPerFrameWayPutIt() {
        float[] out = new float[3];
        // A fresh world, a tick's fraction, a day in, and a long-running world's sky clock.
        float[] times = {0f, 0.37f, 24_000.5f, 3_456_789.25f};
        for (float time : times) {
            for (int i = 0; i < DysonSkyMath.MAX_SWARM_POINTS; i++) {
                float radius = DysonSkyMath.RADIUS[i];
                float angle = DysonSkyMath.PHASE[i] + time * 0.012f * DysonSkyMath.DIRECTION[i] * (1.2f - radius);
                Vector3f old = oldOrbitPoint(radius, angle, DysonSkyMath.SQUASH[i], DysonSkyMath.ROLL[i]);
                DysonSkyMath.swarmPoint(i, time, SKY_RADIUS, out);
                String at = "point " + i + " at time " + time;
                assertEquals(old.x, out[0], PLACE_TOLERANCE, at + " x");
                assertEquals(old.y, out[1], PLACE_TOLERANCE, at + " y");
                assertEquals(old.z, out[2], PLACE_TOLERANCE, at + " z");
            }
        }
    }

    @Test
    void theSwarmMovesWithTime() {
        float[] before = new float[3];
        float[] after = new float[3];
        DysonSkyMath.swarmPoint(0, 0f, SKY_RADIUS, before);
        DysonSkyMath.swarmPoint(0, 600f, SKY_RADIUS, after);
        float moved = (float) Math.sqrt(sq(after[0] - before[0]) + sq(after[1] - before[1]) + sq(after[2] - before[2]));
        // 600 ticks at 0.012 rad a tick, slowed by (1.2 - radius), round an orbit about 16 blocks across: several blocks.
        assertEquals(true, moved > 2f, "the first point moved only " + moved + " blocks in 600 ticks");
    }

    @Test
    void theShimmerStaysInItsRangeAndSweepsIt() {
        float lowest = 1f;
        float highest = 0f;
        for (int i = 0; i < DysonSkyMath.MAX_SWARM_POINTS; i++) {
            for (float time = 0f; time < 3_000f; time += 7.3f) {
                float shimmer = DysonSkyMath.shimmer(i, time);
                assertTrue(shimmer >= 1f - DysonSkyMath.SHIMMER_DEPTH - 1.0E-5f && shimmer <= 1f + 1.0E-5f,
                        "point " + i + " at " + time + " shimmers at " + shimmer);
                lowest = Math.min(lowest, shimmer);
                highest = Math.max(highest, shimmer);
            }
        }
        // It is a shimmer, not a constant: the points go from near full to near the bottom of the range.
        assertTrue(highest > 0.99f && lowest < 1f - DysonSkyMath.SHIMMER_DEPTH + 0.01f, "the shimmer spans " + lowest + " to " + highest);
        assertTrue(DysonSkyMath.SHIMMER_DEPTH <= 0.5f, "a shimmer never dims a point by more than half");
    }

    @Test
    void theShimmerNeverFlashes() {
        // No point changes by more than a hundredth in a tick, at any time, so no point ever blinks (n1206g-swarm-glints).
        for (int i = 0; i < DysonSkyMath.MAX_SWARM_POINTS; i++) {
            for (float time : new float[]{0f, 113.5f, 24_000f, 3_456_789f}) {
                float before = DysonSkyMath.shimmer(i, time);
                for (int tick = 1; tick <= 400; tick++) {
                    float now = DysonSkyMath.shimmer(i, time + tick);
                    assertTrue(Math.abs(now - before) < 0.01f, "point " + i + " jumps " + (now - before) + " in a tick at " + (time + tick));
                    before = now;
                }
            }
        }
    }

    @Test
    void ribbonsShowOnlyAtAFullSwarm() {
        for (long satellites : new long[]{0, 1, 50, 51, 250, 499}) {
            assertEquals(0f, DysonSkyMath.ribbonAlpha(satellites), 0f, satellites + " satellites");
        }
        for (long satellites : new long[]{500, 501, 2_000}) {
            float alpha = DysonSkyMath.ribbonAlpha(satellites);
            assertTrue(alpha > 0f && alpha <= 0.2f, "a faint ribbon at " + satellites + ", drawn at " + alpha);
        }
    }

    @Test
    void eachRibbonRunsThroughItsBandsPoints() {
        float[] point = new float[3];
        float[] onBand = new float[3];
        for (int i = 0; i < DysonSkyMath.MAX_SWARM_POINTS; i++) {
            int band = i % DysonSkyMath.BANDS;
            float offset = DysonSkyMath.RADIUS[i] - (0.17f + 0.05f * band);
            assertTrue(Math.abs(offset) <= DysonSkyMath.RIBBON_HALF_WIDTH, "point " + i + " lies " + offset + " off its ribbon");
            float time = 1_234.5f;
            DysonSkyMath.swarmPoint(i, time, SKY_RADIUS, point);
            DysonSkyMath.bandPoint(band, DysonSkyMath.orbitAngle(i, time), offset, SKY_RADIUS, onBand);
            for (int k = 0; k < 3; k++) {
                assertEquals(point[k], onBand[k], PLACE_TOLERANCE, "point " + i + " against its band's orbit, axis " + k);
            }
        }
    }

    @Test
    void theRippleMovesOutEvenlyFromTheSunPastEveryBand() {
        assertEquals(DysonSkyMath.RIPPLE_START, DysonSkyMath.rippleRadius(0f), 1.0E-6f);
        assertEquals(DysonSkyMath.RIPPLE_END, DysonSkyMath.rippleRadius(DysonSkyMath.RIPPLE_TICKS), 1.0E-6f);
        float step = DysonSkyMath.rippleRadius(1f) - DysonSkyMath.rippleRadius(0f);
        for (int tick = 1; tick < DysonSkyMath.RIPPLE_TICKS; tick++) {
            assertEquals(step, DysonSkyMath.rippleRadius(tick + 1f) - DysonSkyMath.rippleRadius(tick), 1.0E-5f, "tick " + tick);
        }
        // It starts inside the first band and ends beyond the last, so it passes through every point.
        float innermost = 1f;
        float outermost = 0f;
        for (float radius : DysonSkyMath.RADIUS) {
            innermost = Math.min(innermost, radius);
            outermost = Math.max(outermost, radius);
        }
        assertTrue(DysonSkyMath.RIPPLE_START + 2f * DysonSkyMath.RIPPLE_WIDTH < innermost, "starts inside the first band");
        assertTrue(DysonSkyMath.RIPPLE_END - 2f * DysonSkyMath.RIPPLE_WIDTH > outermost, "ends past the last band");
    }

    @Test
    void theRippleMovesAPointOnlyAsItsFrontPasses() {
        float radius = DysonSkyMath.bandRadius(2);
        float peakAge = -1f;
        float peak = 0f;
        for (float age = 0f; age < DysonSkyMath.RIPPLE_TICKS; age += 0.5f) {
            float shock = DysonSkyMath.ripple(radius, age);
            assertTrue(shock >= 0f && shock <= 1f, "a push of " + shock + " at " + age);
            if (shock > peak) {
                peak = shock;
                peakAge = age;
            }
        }
        // Strongest when the front is on the orbit, nothing well before or after.
        assertEquals(radius, DysonSkyMath.rippleRadius(peakAge), 0.01f, "the strongest push is when the front is at the band");
        assertTrue(peak > 0.3f, "the push at its peak is only " + peak);
        assertEquals(0f, DysonSkyMath.ripple(radius, 0f), 1.0E-3f, "not yet reached at the start");
        assertEquals(0f, DysonSkyMath.ripple(radius, DysonSkyMath.RIPPLE_TICKS - 1f), 1.0E-3f, "long passed at the end");
    }

    @Test
    void noFlareNoRipple() {
        for (float radius : new float[]{0.16f, 0.3f, 0.43f}) {
            assertEquals(0f, DysonSkyMath.ripple(radius, Float.NaN), 0f, "no flare");
            assertEquals(0f, DysonSkyMath.ripple(radius, -1f), 0f, "before the flare");
            assertEquals(0f, DysonSkyMath.ripple(radius, DysonSkyMath.RIPPLE_TICKS), 0f, "once it has passed");
            assertEquals(0f, DysonSkyMath.ripple(radius, 10_000f), 0f, "long after");
        }
    }

    @Test
    void theRippleWeakensAsItSpreads() {
        // The crest itself, on whatever orbit the front is at, at three times.
        float early = DysonSkyMath.ripple(DysonSkyMath.rippleRadius(10f), 10f);
        float middle = DysonSkyMath.ripple(DysonSkyMath.rippleRadius(50f), 50f);
        float late = DysonSkyMath.ripple(DysonSkyMath.rippleRadius(90f), 90f);
        assertTrue(early > middle && middle > late && late > 0f, "crests " + early + ", " + middle + ", " + late);
    }

    @Test
    void aPushedPointLiesFurtherFromTheSun() {
        float[] still = new float[3];
        float[] pushed = new float[3];
        for (int i = 0; i < DysonSkyMath.MAX_SWARM_POINTS; i += 37) {
            DysonSkyMath.swarmPoint(i, 500f, SKY_RADIUS, still);
            DysonSkyMath.swarmPoint(i, 500f, DysonSkyMath.RIPPLE_PUSH, SKY_RADIUS, pushed);
            // The star is at +Y: further from it is lower.
            assertTrue(pushed[1] < still[1], "point " + i + " pushed out should sit lower, " + pushed[1] + " against " + still[1]);
            DysonSkyMath.swarmPoint(i, 500f, 0f, SKY_RADIUS, pushed);
            for (int k = 0; k < 3; k++) {
                assertEquals(still[k], pushed[k], 0f, "point " + i + " with no push, axis " + k);
            }
        }
    }

    @Test
    void aWornSatelliteFallsOutOfItsBandFasterAndFaster() {
        assertEquals(0f, DysonSkyMath.tumbleOut(0f), 0f, "starts on its orbit");
        assertEquals(0f, DysonSkyMath.tumbleOut(-5f), 0f, "before it starts");
        float before = 0f;
        float step = 0f;
        for (int tick = 1; tick <= DysonSkyMath.TUMBLE_TICKS; tick++) {
            float out = DysonSkyMath.tumbleOut(tick);
            assertTrue(out - before > step, "falls faster every tick, tick " + tick);
            step = out - before;
            before = out;
        }
        // Out of its band by the end: further than the bands are apart.
        assertTrue(DysonSkyMath.tumbleOut(DysonSkyMath.TUMBLE_TICKS) > 0.05f, "ends only " + before + " out");
    }

    @Test
    void aWornSatelliteFadesOutWithoutAFlash() {
        assertEquals(1f, DysonSkyMath.tumbleFade(0f), 1.0E-6f, "as bright as the swarm when it starts");
        float envelope = 1f;
        float last = 1f;
        for (float age = 0f; age < DysonSkyMath.TUMBLE_TICKS; age += 1f) {
            float fade = DysonSkyMath.tumbleFade(age);
            float bound = 1f - age / DysonSkyMath.TUMBLE_TICKS;
            assertTrue(fade >= 0f && fade <= bound + 1.0E-6f, "at " + age + " drawn at " + fade + ", above its fading " + bound);
            assertTrue(Math.abs(fade - last) < 0.05f, "a jump of " + (fade - last) + " at " + age);
            last = fade;
        }
        assertEquals(0f, DysonSkyMath.tumbleFade(DysonSkyMath.TUMBLE_TICKS), 0f, "gone at the end");
        assertEquals(0f, DysonSkyMath.tumbleFade(-1f), 0f, "nothing before");
        assertEquals(0f, DysonSkyMath.tumbleFade(Float.NaN), 0f, "nothing without a start");
    }

    @Test
    void theSatellitesThatTumbleAreThePointsThatLeftTheSky() {
        // 300 live satellites to 290: the sky drew 420 points and now draws 406; points 419 down to 406 are the ones that went.
        for (int k = 0; k < 14; k++) {
            assertEquals(419 - k, DysonSkyMath.tumblePoint(k, 10, 420, 406), "tumble " + k);
        }
        // More worn than points left the sky (a full swarm stays at 700 points): the rest come from the points still drawn, all in range.
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int k = 0; k < 24; k++) {
            int point = DysonSkyMath.tumblePoint(k, 37, 700, 700);
            assertTrue(point >= 0 && point < 700, "tumble " + k + " from point " + point);
            seen.add(point);
        }
        assertTrue(seen.size() > 20, "24 tumbles from only " + seen.size() + " points");
        assertEquals(0, DysonSkyMath.tumblePoint(3, 5, 0, 0), "nothing drawn before or after");
    }

    @Test
    void aQuadsCornersAreEachCornerPutThroughTheFrame() {
        Random random = new Random(20261202L);
        Matrix4f frame = new Matrix4f()
                .translate(3f, -7f, 11f)
                .rotateXYZ(0.4f, -1.1f, 2.3f)
                .scale(1.5f);
        float[] out = new float[12];
        for (int n = 0; n < 200; n++) {
            Vector3f center;
            if (n == 0) {
                // On the axis the side is taken across from, where the old way fell back to +X.
                center = new Vector3f(0f, 0f, SKY_RADIUS);
            } else if (n == 1) {
                center = new Vector3f(0.5f, 0.3f, -SKY_RADIUS);
            } else if (n == 2) {
                center = new Vector3f(0f, SKY_RADIUS, 0f);
            } else {
                center = new Vector3f(random.nextFloat() * 2f - 1f, random.nextFloat() * 2f - 1f, random.nextFloat() * 2f - 1f)
                        .normalize(SKY_RADIUS);
            }
            float size = 0.2f + random.nextFloat();
            float[] old = oldQuadCorners(frame, center, size);
            DysonSkyMath.quadCorners(frame, center.x, center.y, center.z, size, out);
            for (int k = 0; k < 12; k++) {
                assertEquals(old[k], out[k], 1.0E-3f, "quad " + n + " at " + center + ", value " + k);
            }
        }
    }

    /** The old orbitPoint: the circle squashed and rolled, then put on the sphere by its angular distance and its bearing. */
    private static Vector3f oldOrbitPoint(float radius, float angle, float squash, float roll) {
        float x = radius * Mth.cos(angle);
        float z = radius * Mth.sin(angle) * squash;
        float xr = x * Mth.cos(roll) - z * Mth.sin(roll);
        float zr = x * Mth.sin(roll) + z * Mth.cos(roll);
        return oldOnSphere((float) Math.hypot(xr, zr), (float) Math.atan2(zr, xr));
    }

    /** The old onSphere, with the tilt every caller passed, 0. */
    private static Vector3f oldOnSphere(float radius, float angle) {
        float sin = Mth.sin(radius);
        Vector3f p = new Vector3f(sin * Mth.cos(angle), Mth.cos(radius), sin * Mth.sin(angle));
        float c = Mth.cos(0f);
        float s = Mth.sin(0f);
        return new Vector3f(p.x, p.y * c - p.z * s, p.y * s + p.z * c).mul(SKY_RADIUS);
    }

    /** The old quad: each corner built from the normal's two tangents, then put through the frame on its own. */
    private static float[] oldQuadCorners(Matrix4f frame, Vector3f center, float size) {
        Vector3f normal = new Vector3f(center).normalize();
        Vector3f u = normal.cross(0f, 0f, 1f, new Vector3f());
        if (u.lengthSquared() < 1.0E-4f) {
            u.set(1f, 0f, 0f);
        }
        u.normalize(size);
        Vector3f v = new Vector3f(normal).cross(u).normalize(size);
        float[] out = new float[12];
        int[][] signs = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (int k = 0; k < 4; k++) {
            float su = signs[k][0];
            float sv = signs[k][1];
            Vector3f p = frame.transformPosition(center.x + u.x * su + v.x * sv, center.y + u.y * su + v.y * sv,
                    center.z + u.z * su + v.z * sv, new Vector3f());
            out[k * 3] = p.x;
            out[k * 3 + 1] = p.y;
            out[k * 3 + 2] = p.z;
        }
        return out;
    }

    private static float sq(float x) {
        return x * x;
    }
}
