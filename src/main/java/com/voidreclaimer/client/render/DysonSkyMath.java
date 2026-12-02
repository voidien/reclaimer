package com.voidreclaimer.client.render;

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
        float radius = RADIUS[i];
        float angle = PHASE[i] + time * SWARM_ANGULAR_SPEED * DIRECTION[i] * (1.2f - radius);
        float x = radius * Mth.cos(angle);
        float z = radius * Mth.sin(angle) * SQUASH[i];
        float cos = ROLL_COS[i];
        float sin = ROLL_SIN[i];
        float xr = x * cos - z * sin;
        float zr = x * sin + z * cos;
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
