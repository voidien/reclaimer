package com.voidreclaimer.ship.motion;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

/**
 * A ship's shape as a few boxes, for the sweep of fast ships ({@link ShipSweep}): its whole blocks merged into the largest boxes that
 * fit, row by row, then sheet by sheet, then layer by layer, and each other part (a slab, a pane) as it is. A hull of a few hundred blocks
 * comes down to tens of boxes. In the ship's own coordinates. Pure, so it is unit tested.
 */
public final class ShipShape {
    private ShipShape() {}

    /** Boxes that together fill exactly {@code cubes} (whole blocks, by their lowest corner), then each of {@code parts} as it is. */
    public static List<AABB> boxes(Set<BlockPos> cubes, List<AABB> parts) {
        LongSet left = new LongOpenHashSet();
        for (BlockPos pos : cubes) {
            left.add(pos.asLong());
        }
        List<BlockPos> order = new ArrayList<>(cubes);
        order.sort(Comparator.<BlockPos>comparingInt(pos -> pos.getY()).thenComparingInt(pos -> pos.getZ()).thenComparingInt(pos -> pos.getX()));
        List<AABB> boxes = new ArrayList<>();
        for (BlockPos start : order) {
            if (!left.contains(start.asLong())) {
                continue;
            }
            int x0 = start.getX(), y0 = start.getY(), z0 = start.getZ();
            int x1 = x0;
            while (left.contains(BlockPos.asLong(x1 + 1, y0, z0))) {
                x1++;
            }
            int z1 = z0;
            while (filled(left, x0, x1, y0, y0, z1 + 1, z1 + 1)) {
                z1++;
            }
            int y1 = y0;
            while (filled(left, x0, x1, y1 + 1, y1 + 1, z0, z1)) {
                y1++;
            }
            for (int x = x0; x <= x1; x++) {
                for (int y = y0; y <= y1; y++) {
                    for (int z = z0; z <= z1; z++) {
                        left.remove(BlockPos.asLong(x, y, z));
                    }
                }
            }
            boxes.add(new AABB(x0, y0, z0, x1 + 1, y1 + 1, z1 + 1));
        }
        boxes.addAll(parts);
        return boxes;
    }

    private static boolean filled(LongSet left, int x0, int x1, int y0, int y1, int z0, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    if (!left.contains(BlockPos.asLong(x, y, z))) {
                        return false;
                    }
                }
            }
        }
        return true;
    }
}
