package com.voidreclaimer.hull.tube;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.Vec3;

/** Where each axis of a thing points once it is turned (or mirrored): one of the 48 ways a cube goes back into itself. */
public record TubeTurn(Direction x, Direction y, Direction z) {
    public static final TubeTurn NONE = new TubeTurn(Direction.EAST, Direction.UP, Direction.SOUTH);
    /** All 48, the turns before the mirrored ones; saved states count on this order. */
    static final List<TubeTurn> ALL = all();

    private static List<TubeTurn> all() {
        List<TubeTurn> turns = new ArrayList<>();
        List<TubeTurn> mirrored = new ArrayList<>();
        for (Direction x : Direction.values()) {
            for (Direction y : Direction.values()) {
                if (y.getAxis() == x.getAxis()) {
                    continue;
                }
                Vec3i across = x.getNormal().cross(y.getNormal());
                Direction z = Direction.fromDelta(across.getX(), across.getY(), across.getZ());
                turns.add(new TubeTurn(x, y, z));
                mirrored.add(new TubeTurn(x, y, z.getOpposite()));
            }
        }
        turns.addAll(mirrored);
        return List.copyOf(turns);
    }

    public Direction turn(Direction way) {
        Direction out = switch (way.getAxis()) {
            case X -> x;
            case Y -> y;
            case Z -> z;
        };
        return way.getAxisDirection() == Direction.AxisDirection.POSITIVE ? out : out.getOpposite();
    }

    public Vec3i turn(Vec3i cell) {
        return new Vec3i(sum(cell.getX(), cell.getY(), cell.getZ(), Direction.Axis.X), sum(cell.getX(), cell.getY(), cell.getZ(), Direction.Axis.Y),
                sum(cell.getX(), cell.getY(), cell.getZ(), Direction.Axis.Z));
    }

    private int sum(int a, int b, int c, Direction.Axis on) {
        return a * x.getNormal().get(on) + b * y.getNormal().get(on) + c * z.getNormal().get(on);
    }

    /** Which way {@code way} points once turned. */
    public Vec3 turn(Vec3 way) {
        return Vec3.atLowerCornerOf(x.getNormal()).scale(way.x).add(Vec3.atLowerCornerOf(y.getNormal()).scale(way.y)).add(Vec3.atLowerCornerOf(z.getNormal()).scale(way.z));
    }

    /** A point of the block (0 to 1 each way), turned about the block's middle. */
    public Vec3 point(Vec3 at) {
        return turn(at.subtract(0.5, 0.5, 0.5)).add(0.5, 0.5, 0.5);
    }

    /** {@link #point} for numbers in threes. */
    public float[] points(float[] at) {
        float[] out = new float[at.length];
        for (int i = 0; i < at.length; i += 3) {
            Vec3 point = point(new Vec3(at[i], at[i + 1], at[i + 2]));
            out[i] = (float) point.x;
            out[i + 1] = (float) point.y;
            out[i + 2] = (float) point.z;
        }
        return out;
    }

    /** This turn after {@code first}. */
    public TubeTurn after(TubeTurn first) {
        return new TubeTurn(turn(first.x), turn(first.y), turn(first.z));
    }

    public TubeTurn back() {
        for (TubeTurn turn : ALL) {
            if (turn.after(this).equals(NONE)) {
                return turn;
            }
        }
        throw new IllegalStateException("no way back from " + this);
    }
}
