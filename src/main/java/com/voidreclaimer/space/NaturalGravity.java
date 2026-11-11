package com.voidreclaimer.space;

import com.voidreclaimer.asteroid.AsteroidBody;
import com.voidreclaimer.asteroid.AsteroidField;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The gravity of big asteroids (held bodies plan step 3.4, the owner's answers of 2026-11-10): a rock of enough blocks pulls toward its
 * middle like a point-mode Gravity Generator, weakly, with no power and no block. Where the rocks are is a pure function of the world
 * seed ({@link AsteroidField}), so their fields are too, and both sides work them out alike. Pure, so it is unit tested.
 */
public final class NaturalGravity {
    /** No natural field reaches further than this from its rock's middle, so a point is reached only from its cell and those beside it. */
    public static final double MOST_REACH = 384.0;
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

    /**
     * @param minBlocks a rock pulls from this many blocks up ({@link #blocks})
     * @param strength  its pull, as a share of normal gravity
     * @param reach     its field's radius, as a multiple of the furthest its rock reaches from its middle
     */
    public record Rules(double minBlocks, double strength, double reach) {
        public boolean off() {
            return !(strength > 0.0) || !(reach > 0.0);
        }
    }

    private NaturalGravity() {}

    /** About how many blocks {@code body} is made of: its smooth shape's volume (the surface noise adds and takes away alike). */
    public static double blocks(AsteroidBody body) {
        return 4.0 / 3.0 * Math.PI * body.rx() * body.ry() * body.rz();
    }

    /** The field of {@code body}, or null for a rock too small to pull. */
    @javax.annotation.Nullable
    public static GravityFields.Field field(AsteroidBody body, Rules rules) {
        if (rules.off() || blocks(body) < rules.minBlocks()) {
            return null;
        }
        double radius = Math.min(MOST_REACH, body.maxExtent() * rules.reach());
        return new GravityFields.Field(GravityMode.POINT, body.center(), UP, radius, GravityField.pullOnly(rules.strength()), null, Direction.UP, body.center(), null);
    }

    /** The block at the middle of {@code body} its pull hangs on, where its Dense Core is generated; null for a rock too small to pull. */
    @javax.annotation.Nullable
    public static BlockPos core(AsteroidBody body, Rules rules) {
        return field(body, rules) == null ? null : BlockPos.containing(body.center());
    }

    /** The fields of the rocks in cell (cx, cy, cz) of {@code asteroids}, in the cell's own order. */
    public static List<GravityFields.Field> fieldsIn(AsteroidField asteroids, int cx, int cy, int cz, Rules rules) {
        List<GravityFields.Field> out = new ArrayList<>();
        for (AsteroidBody body : asteroids.bodiesIn(cx, cy, cz)) {
            GravityFields.Field field = field(body, rules);
            if (field != null) {
                out.add(field);
            }
        }
        return List.copyOf(out);
    }

    /** How many of a rock's blocks are looked at to tell how much of it is left ({@link #samples}). */
    public static final int SAMPLES = 128;
    private static final long SAMPLE_SALT = 0x5A3D_91E7_0C2BL;

    /**
     * Up to {@value #SAMPLES} blocks of {@code body} as it was generated, the same every time, spread through all of it: counting how
     * many are still there tells how much of the rock is left without reading every block of it.
     */
    public static List<BlockPos> samples(AsteroidBody body) {
        java.util.Random random = new java.util.Random(body.noiseSeed() ^ SAMPLE_SALT);
        List<BlockPos> out = new ArrayList<>(SAMPLES);
        Vec3 c = body.center();
        for (int tries = 0; tries < SAMPLES * 32 && out.size() < SAMPLES; tries++) {
            int x = Mth.floor(c.x + (random.nextDouble() * 2.0 - 1.0) * body.rx() * AsteroidBody.OUTER);
            int y = Mth.floor(c.y + (random.nextDouble() * 2.0 - 1.0) * body.ry() * AsteroidBody.OUTER);
            int z = Mth.floor(c.z + (random.nextDouble() * 2.0 - 1.0) * body.rz() * AsteroidBody.OUTER);
            if (body.contains(x + 0.5, y + 0.5, z + 0.5)) {
                out.add(new BlockPos(x, y, z));
            }
        }
        return out;
    }

    /**
     * The share left of a rock, from a look at it (the owner's answer of 2026-11-10: the field weakens as the rock is mined and ends
     * when the core block is gone; the answer of 2026-11-11: under a tenth of the rock left, {@link #END_SHARE}, the field ends too).
     *
     * @param solid  how many of the {@code seen} sample blocks are still there
     * @param seen   how many sample blocks lay in loaded chunks, of {@code samples}
     * @param core   whether the block at its middle is still there, or null when its chunk is not loaded
     * @param before the share it had: kept wherever too little was seen to say
     */
    /** Under this share of a rock left its field ends, core or no core (the owner's answer of 2026-11-11). */
    public static final float END_SHARE = 0.1f;

    public static float left(int solid, int seen, int samples, @javax.annotation.Nullable Boolean core, float before) {
        if (core == null) {
            // Nothing is known of the core: a rock ended by its core stays ended, and no other is ended or measured by half a look.
            return before;
        }
        if (!core) {
            return 0.0f;
        }
        if (samples <= 0 || seen * 2 < samples) {
            // Too little is seen to measure it: what it had, so a rock mined hollow stays ended until a fuller look says otherwise.
            return before;
        }
        float share = solid / (float) seen;
        return share < END_SHARE ? 0.0f : share;
    }

    /** {@code field} with {@code left} of its rock: itself for a whole rock, null for one that pulls no more. */
    @javax.annotation.Nullable
    public static GravityFields.Field worn(GravityFields.Field field, float left) {
        if (left >= 1.0f) {
            return field;
        }
        if (!(left > 0.0f)) {
            return null;
        }
        return new GravityFields.Field(field.mode(), field.centre(), field.up(), field.radius(), field.strength() * left, field.ship(), field.facing(), field.localCentre(), field.box());
    }

    /** The rocks of {@code asteroids} whose field, whole, holds {@code at}. */
    public static List<AsteroidBody> bodiesAt(AsteroidField asteroids, Rules rules, Vec3 at) {
        List<AsteroidBody> out = new ArrayList<>(2);
        for (int cx = cell(at.x - MOST_REACH); cx <= cell(at.x + MOST_REACH); cx++) {
            for (int cy = cell(at.y - MOST_REACH); cy <= cell(at.y + MOST_REACH); cy++) {
                for (int cz = cell(at.z - MOST_REACH); cz <= cell(at.z + MOST_REACH); cz++) {
                    for (AsteroidBody body : asteroids.bodiesIn(cx, cy, cz)) {
                        GravityFields.Field field = field(body, rules);
                        if (field != null && at.distanceToSqr(field.centre()) <= field.radius() * field.radius()) {
                            out.add(body);
                        }
                    }
                }
            }
        }
        return out;
    }

    /** The fields of one cell, however the caller keeps them. */
    @FunctionalInterface
    public interface Cells {
        List<GravityFields.Field> in(int cx, int cy, int cz);
    }

    /**
     * The natural fields whose sphere holds {@code at}, read from its own cell and any beside it near enough for a field to reach across
     * the wall between them ({@link #MOST_REACH}): eight cells at the very most, one far from every wall.
     */
    public static List<GravityFields.Field> at(Vec3 at, Cells cells) {
        List<GravityFields.Field> out = null;
        for (int cx = cell(at.x - MOST_REACH); cx <= cell(at.x + MOST_REACH); cx++) {
            for (int cy = cell(at.y - MOST_REACH); cy <= cell(at.y + MOST_REACH); cy++) {
                for (int cz = cell(at.z - MOST_REACH); cz <= cell(at.z + MOST_REACH); cz++) {
                    for (GravityFields.Field field : cells.in(cx, cy, cz)) {
                        if (at.distanceToSqr(field.centre()) <= field.radius() * field.radius()) {
                            if (out == null) {
                                out = new ArrayList<>(2);
                            }
                            out.add(field);
                        }
                    }
                }
            }
        }
        return out == null ? List.of() : out;
    }

    private static int cell(double coordinate) {
        return Mth.floor(coordinate / AsteroidField.CELL);
    }
}
