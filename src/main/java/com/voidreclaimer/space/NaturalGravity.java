package com.voidreclaimer.space;

import com.voidreclaimer.asteroid.AsteroidBody;
import com.voidreclaimer.asteroid.AsteroidField;
import java.util.ArrayList;
import java.util.List;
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
        return new GravityFields.Field(GravityMode.POINT, body.center(), UP, radius, GravityField.strength(rules.strength()), null, Direction.UP, body.center());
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
