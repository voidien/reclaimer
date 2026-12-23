package com.voidreclaimer.hull;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * What an {@link EngineHousingBlock} is cut to: as if it stood on a floor with its exhaust up, a pillar whose corners are cut off where neither
 * side beside them touches anything. With the other two sides joined, as in the corner of a ring round a thruster, the cut goes from corner to
 * corner, so a ring of eight is eight-sided; otherwise it is a small one. Which sides are joined is four bits, in {@link #SIDES}' order.
 */
public final class HousingShape {
    /** The sides that can be joined, in the order of the bits; each corner lies between a side and the next. */
    public static final List<Direction> SIDES = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);
    /** A small cut, in sixteenths. */
    private static final int SMALL = 4;
    private static final VoxelShape[] MADE = new VoxelShape[6 * 16];

    private HousingShape() {}

    static boolean joined(int sides, int side) {
        return (sides >> Math.floorMod(side, 4) & 1) != 0;
    }

    /** How much of the corner between {@code side} and the next is cut off, in sixteenths along both. */
    static int cut(int sides, int side) {
        if (joined(sides, side) || joined(sides, side + 1)) {
            return 0;
        }
        return joined(sides, side + 2) && joined(sides, side + 3) ? 16 : SMALL;
    }

    /** Its outline seen from above, x and z in sixteenths: from the north side's west end, eastward and round. */
    public static List<int[]> outline(int sides) {
        int northEast = cut(sides, 0);
        int southEast = cut(sides, 1);
        int southWest = cut(sides, 2);
        int northWest = cut(sides, 3);
        int[][] all = {{northWest, 0}, {16 - northEast, 0}, {16, northEast}, {16, 16 - southEast}, {16 - southEast, 16}, {southWest, 16}, {0, 16 - southWest}, {0, northWest}};
        List<int[]> out = new ArrayList<>();
        for (int[] point : all) {
            if (out.isEmpty() || !same(out.get(out.size() - 1), point)) {
                out.add(point);
            }
        }
        if (same(out.get(0), out.get(out.size() - 1))) {
            out.remove(out.size() - 1);
        }
        return out;
    }

    private static boolean same(int[] a, int[] b) {
        return a[0] == b[0] && a[1] == b[1];
    }

    /** What it takes up, in steps of two sixteenths along a cut. */
    static VoxelShape boxes(Direction facing, int sides) {
        int at = facing.ordinal() * 16 + sides;
        VoxelShape made = MADE[at];
        if (made == null) {
            made = Shapes.empty();
            for (int z = 0; z < 16; z += 2) {
                int least = 16;
                int most = 0;
                for (int x = 0; x < 16; x += 2) {
                    if (inside(sides, x + 1, z + 1)) {
                        least = Math.min(least, x);
                        most = Math.max(most, x + 2);
                    }
                }
                if (most > least) {
                    made = Shapes.or(made, Shapes.create(OnFace.turned(facing, new AABB(least / 16.0, 0, z / 16.0, most / 16.0, 1, (z + 2) / 16.0))));
                }
            }
            MADE[at] = made;
        }
        return made;
    }

    private static boolean inside(int sides, int x, int z) {
        return 16 - x + z >= cut(sides, 0) && 32 - x - z >= cut(sides, 1) && x + 16 - z >= cut(sides, 2) && x + z >= cut(sides, 3);
    }
}
