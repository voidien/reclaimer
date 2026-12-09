package com.voidreclaimer.client.render;

import com.voidreclaimer.dyson.DysonTiers;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Matrix4f;

/**
 * The pure maths of {@link DysonSky}, kept apart so it can be tested: the swarm's points and the corners of a sky quad.
 *
 * <p>A swarm point's orbit (its band's radius, flatness, roll and direction, its own phase and its size) depends only on its
 * index, so it is drawn once here, from the same seed in the same order the sky drew it every frame before (radius, phase, size
 * for each point in turn): every point keeps its band and its place. Only the angle round the orbit moves with time, and
 * {@link #swarmPoint} works out where that puts the point with no allocation.
 */
final class DysonSkyMath {
    static final int MAX_SWARM_POINTS = 700;
    static final int BANDS = 6;
    static final float SWARM_ANGULAR_SPEED = 0.012f;
    static final long SWARM_SEED = 0xD750_5A3AL;

    /**
     * The glint, a slow shimmer and never a flash (the owner's answer n1206g-swarm-glints): a point's brightness goes from 1 down to
     * {@code 1 - SHIMMER_DEPTH} and back as it goes round its orbit, so a soft bright patch drifts round each band.
     */
    static final float SHIMMER_DEPTH = 0.35f;
    /** How fast the bright patch itself creeps round the orbit (radians a tick), on top of the points' own motion. */
    static final float SHIMMER_DRIFT = 0.004f;
    /** Live satellites at which the bands join into faint continuous ribbons round the sun (n1206g-swarm-ribbons). */
    static final long RIBBON_SATELLITES = DysonTiers.SWARM_FULL;
    /** How opaque a ribbon is drawn: faint, under the points. */
    static final float RIBBON_ALPHA = 0.12f;
    /** Half a ribbon's width, in radians from its band's middle: the band's points spread 0.02 round 0.01. */
    static final float RIBBON_HALF_WIDTH = 0.012f;

    /** Angular distance (radians) of each point's orbit from the star. */
    static final float[] RADIUS = new float[MAX_SWARM_POINTS];
    /** Where on its orbit each point starts. */
    static final float[] PHASE = new float[MAX_SWARM_POINTS];
    /** Half the side of each point's quad. */
    static final float[] SIZE = new float[MAX_SWARM_POINTS];
    /** How flat each point's orbit is: 1 a circle. */
    static final float[] SQUASH = new float[MAX_SWARM_POINTS];
    /** How far each point's orbit is rolled about the star. */
    static final float[] ROLL = new float[MAX_SWARM_POINTS];
    /** Which way round each point goes, and how much slower the odd bands are. */
    static final float[] DIRECTION = new float[MAX_SWARM_POINTS];
    private static final float[] ROLL_COS = new float[MAX_SWARM_POINTS];
    private static final float[] ROLL_SIN = new float[MAX_SWARM_POINTS];

    static {
        RandomSource random = RandomSource.create(SWARM_SEED);
        for (int i = 0; i < MAX_SWARM_POINTS; i++) {
            int band = i % BANDS;
            RADIUS[i] = 0.16f + 0.05f * band + random.nextFloat() * 0.02f;
            // Inclined orbits around the star: ellipses of different flatness and roll, all centred on it.
            SQUASH[i] = 0.3f + 0.7f * (band % 3) / 2f;
            ROLL[i] = band * 0.55f;
            PHASE[i] = random.nextFloat() * Mth.TWO_PI;
            DIRECTION[i] = band % 2 == 0 ? 1f : -0.7f;
            SIZE[i] = 0.35f + random.nextFloat() * 0.35f;
            ROLL_COS[i] = Mth.cos(ROLL[i]);
            ROLL_SIN[i] = Mth.sin(ROLL[i]);
        }
    }

    private DysonSkyMath() {}

    /**
     * Writes where swarm point {@code i} is at {@code time} into {@code out[0..2]}: on the sky sphere of radius {@code skyRadius}
     * with the star at +Y. The orbit is a circle squashed along one axis, then rolled about the star; the point on the sphere is
     * {@code (sin d * x / d, cos d, sin d * z / d)}, where {@code d} is the angular distance from the star.
     */
    static void swarmPoint(int i, float time, float skyRadius, float[] out) {
        onOrbit(RADIUS[i], orbitAngle(i, time), SQUASH[i], ROLL_COS[i], ROLL_SIN[i], skyRadius, out);
    }

    /** Where round its orbit (radians) point {@code i} is at {@code time}. */
    static float orbitAngle(int i, float time) {
        return PHASE[i] + time * SWARM_ANGULAR_SPEED * DIRECTION[i] * (1.2f - RADIUS[i]);
    }

    /**
     * How bright point {@code i} is drawn at {@code time}, from {@code 1 - SHIMMER_DEPTH} to 1: a cosine of its place round the orbit,
     * twice round, so each band has two soft bright patches that creep round it. The fastest point changes by under a hundredth a tick.
     */
    static float shimmer(int i, float time) {
        float wave = 0.5f + 0.5f * Mth.cos(2f * orbitAngle(i, time) + ROLL[i] + time * SHIMMER_DRIFT);
        return 1f - SHIMMER_DEPTH * wave;
    }

    /** How opaque the ribbons are with {@code satellites} live: none below {@link #RIBBON_SATELLITES}, faint from there. */
    static float ribbonAlpha(long satellites) {
        return satellites >= RIBBON_SATELLITES ? RIBBON_ALPHA : 0f;
    }

    /**
     * Writes the point at {@code angle} round band {@code band}'s middle orbit, {@code offset} radians out from it, into
     * {@code out[0..2]}: the orbit every point of the band keeps near (its radius 0.16 + 0.05 band plus 0 to 0.02).
     */
    static void bandPoint(int band, float angle, float offset, float skyRadius, float[] out) {
        float roll = band * 0.55f;
        onOrbit(0.17f + 0.05f * band + offset, angle, 0.3f + 0.7f * (band % 3) / 2f, Mth.cos(roll), Mth.sin(roll), skyRadius, out);
    }

    /**
     * The point at {@code angle} round an orbit of angular radius {@code radius} round the star: the circle squashed along one axis,
     * then rolled about the star; on the sphere it is {@code (sin d * x / d, cos d, sin d * z / d)}, {@code d} its distance from the star.
     */
    private static void onOrbit(float radius, float angle, float squash, float rollCos, float rollSin, float skyRadius, float[] out) {
        float x = radius * Mth.cos(angle);
        float z = radius * Mth.sin(angle) * squash;
        float xr = x * rollCos - z * rollSin;
        float zr = x * rollSin + z * rollCos;
        // Never 0: the smallest orbit is 0.16 rad out and the flattest keeps 0.3 of it.
        float distance = (float) Math.sqrt(xr * xr + zr * zr);
        float scale = Mth.sin(distance) / distance * skyRadius;
        out[0] = xr * scale;
        out[1] = Mth.cos(distance) * skyRadius;
        out[2] = zr * scale;
    }

    /**
     * Writes the four corners of a quad of half-side {@code size} centred on {@code (cx, cy, cz)} and facing the middle of the
     * sky sphere, put through {@code frame}, into {@code out[0..11]} (x, y, z for each corner in drawing order). The centre goes
     * through the frame once as a point and the quad's two sides once as directions; each corner is then a sum of the three,
     * which is the same as putting each corner through the frame, as the frame is affine.
     */
    static void quadCorners(Matrix4f frame, float cx, float cy, float cz, float size, float[] out) {
        float inverse = 1f / (float) Math.sqrt(cx * cx + cy * cy + cz * cz);
        float nx = cx * inverse;
        float ny = cy * inverse;
        float nz = cz * inverse;
        // u = normal x (0, 0, 1), made size long; at the poles that is nothing, so take +X.
        float ux;
        float uy;
        float across = nx * nx + ny * ny;
        if (across < 1.0E-4f) {
            ux = size;
            uy = 0f;
        } else {
            float k = size / (float) Math.sqrt(across);
            ux = ny * k;
            uy = -nx * k;
        }
        // v = normal x u (u has no z), made size long.
        float vx = -nz * uy;
        float vy = nz * ux;
        float vz = nx * uy - ny * ux;
        float kv = size / (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
        vx *= kv;
        vy *= kv;
        vz *= kv;
        float m00 = frame.m00(), m01 = frame.m01(), m02 = frame.m02();
        float m10 = frame.m10(), m11 = frame.m11(), m12 = frame.m12();
        float m20 = frame.m20(), m21 = frame.m21(), m22 = frame.m22();
        float px = m00 * cx + m10 * cy + m20 * cz + frame.m30();
        float py = m01 * cx + m11 * cy + m21 * cz + frame.m31();
        float pz = m02 * cx + m12 * cy + m22 * cz + frame.m32();
        float tux = m00 * ux + m10 * uy;
        float tuy = m01 * ux + m11 * uy;
        float tuz = m02 * ux + m12 * uy;
        float tvx = m00 * vx + m10 * vy + m20 * vz;
        float tvy = m01 * vx + m11 * vy + m21 * vz;
        float tvz = m02 * vx + m12 * vy + m22 * vz;
        // Corners (-1, -1), (1, -1), (1, 1), (-1, 1) in u and v.
        out[0] = px - tux - tvx;
        out[1] = py - tuy - tvy;
        out[2] = pz - tuz - tvz;
        out[3] = px + tux - tvx;
        out[4] = py + tuy - tvy;
        out[5] = pz + tuz - tvz;
        out[6] = px + tux + tvx;
        out[7] = py + tuy + tvy;
        out[8] = pz + tuz + tvz;
        out[9] = px - tux + tvx;
        out[10] = py - tuy + tvy;
        out[11] = pz - tuz + tvz;
    }
}
