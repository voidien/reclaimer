package com.voidreclaimer.client.render;

import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.GravityMode;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Which cells a Gravity Generator's field preview draws (the owner's answer of 2026-11-10: phantom blocks in the world, as a Data
 * Monolith's ghost print): the skin of the field, cell by cell, in the generator's own block coordinates with the generator at the
 * origin. A big field is thinned to a cage of lines so it stays cheap to draw; a box always keeps its twelve edges.
 */
public final class FieldPreview {
    /** The most cells one preview draws before it is thinned further. */
    public static final int MOST = 3000;
    /** The widest grid looked at, in cells a side: a field larger than this is sampled every few blocks. */
    static final int WIDEST = 129;
    private static final int COARSEST = 64;

    private FieldPreview() {}

    /** A field as its generator is set: {@code box} only ever with a plane field. */
    public record Shape(GravityMode mode, boolean box, Direction facing, int radius, int width, int height, int depth) {
        /** How far from the generator the field reaches at most, in whole blocks. */
        int reach() {
            return box ? (int) Math.ceil(GravityField.boxReach(width, height, depth)) : radius;
        }
    }

    /** Whether the middle of the cell {@code (x, y, z)} from the generator is in the field: where a body's middle would be pulled. */
    public static boolean inside(Shape shape, int x, int y, int z) {
        Direction facing = shape.facing();
        // The cell's middle from the generator's is (x, y, z); its height over the face the generator stands on is half a block more.
        double over = x * facing.getStepX() + y * facing.getStepY() + z * facing.getStepZ() + 0.5;
        if (shape.box()) {
            Vec3[] axes = GravityField.boxAxes(facing);
            double across = x * axes[0].x + y * axes[0].y + z * axes[0].z;
            double along = x * axes[1].x + y * axes[1].y + z * axes[1].z;
            return over >= -GravityField.BEHIND && over <= shape.height() && Math.abs(across) <= shape.width() / 2.0 && Math.abs(along) <= shape.depth() / 2.0;
        }
        long far = (long) x * x + (long) y * y + (long) z * z;
        return far <= (long) shape.radius() * shape.radius() && (shape.mode() == GravityMode.POINT || over >= -GravityField.BEHIND);
    }

    /** How many blocks apart the cells looked at are: 1 unless the field is wider than {@link #WIDEST}. */
    static int stride(Shape shape) {
        // A box by its longest side, not by the sphere round it: its corners are far out, and its edges must fall on cells looked at.
        int across = shape.box() ? Math.max(Math.max(shape.width(), shape.depth()) + 1, shape.height()) : 2 * shape.radius() + 1;
        return Math.max(1, (int) Math.ceil(across / (double) WIDEST));
    }

    private record Skin(int i, int j, int k, boolean edge) {}

    /** The cells to draw, as offsets from the generator's block: at most about {@link #MOST}, but for a box's edges. */
    public static List<BlockPos> cells(Shape shape) {
        int stride = stride(shape);
        int n = shape.reach() / stride + 1;
        List<Skin> skin = new ArrayList<>();
        for (int i = -n; i <= n; i++) {
            for (int j = -n; j <= n; j++) {
                for (int k = -n; k <= n; k++) {
                    int x = i * stride;
                    int y = j * stride;
                    int z = k * stride;
                    if (!inside(shape, x, y, z)) {
                        continue;
                    }
                    int open = (inside(shape, x - stride, y, z) && inside(shape, x + stride, y, z) ? 0 : 1)
                            + (inside(shape, x, y - stride, z) && inside(shape, x, y + stride, z) ? 0 : 1)
                            + (inside(shape, x, y, z - stride) && inside(shape, x, y, z + stride) ? 0 : 1);
                    if (open > 0) {
                        skin.add(new Skin(i, j, k, shape.box() && open >= 2));
                    }
                }
            }
        }
        for (int step = 1;; step *= 2) {
            int every = step;
            List<Skin> kept = skin.stream().filter(cell -> cell.edge() || onCage(cell, every)).toList();
            if (kept.size() <= MOST || step >= COARSEST) {
                return kept.stream().map(cell -> new BlockPos(cell.i() * stride, cell.j() * stride, cell.k() * stride)).toList();
            }
        }
    }

    /** Whether a skin cell lies on the cage's lines: on two of the three families of planes {@code step} cells apart. */
    private static boolean onCage(Skin cell, int step) {
        return (Math.floorMod(cell.i(), step) == 0 ? 1 : 0) + (Math.floorMod(cell.j(), step) == 0 ? 1 : 0) + (Math.floorMod(cell.k(), step) == 0 ? 1 : 0) >= 2;
    }
}
