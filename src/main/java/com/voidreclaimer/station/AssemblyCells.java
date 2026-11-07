package com.voidreclaimer.station;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;

/**
 * Pure helpers for what a station's heart would gather. They use the neighbours Sable's own fill uses: the 6 faces and the 12
 * edges of a cell (the 18 face-and-edge neighbours), so a block touching another only at a corner is not connected.
 */
public final class AssemblyCells {
    /** The 18 face-and-edge neighbours of a cell, as offsets. */
    static final List<BlockPos> NEIGHBOURS = neighbours();

    private AssemblyCells() {}

    private static List<BlockPos> neighbours() {
        List<BlockPos> out = new ArrayList<>(18);
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    int away = Math.abs(x) + Math.abs(y) + Math.abs(z);
                    if (away == 1 || away == 2) {
                        out.add(new BlockPos(x, y, z));
                    }
                }
            }
        }
        return List.copyOf(out);
    }

    /**
     * The cells connected to {@code start} through solid cells, nearest first, but no more than {@code max}: what a fill capped at
     * the heart's limit reaches. {@code start} counts when it is solid.
     */
    public static Set<BlockPos> flood(BlockPos start, int max, Predicate<BlockPos> solid) {
        Set<BlockPos> seen = new LinkedHashSet<>();
        if (max <= 0 || !solid.test(start)) {
            return seen;
        }
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(start.immutable());
        queue.add(start.immutable());
        while (!queue.isEmpty() && seen.size() < max) {
            BlockPos at = queue.poll();
            for (BlockPos step : NEIGHBOURS) {
                BlockPos next = at.offset(step);
                if (seen.size() >= max) {
                    break;
                }
                if (!seen.contains(next) && solid.test(next)) {
                    seen.add(next);
                    queue.add(next);
                }
            }
        }
        return seen;
    }

    /**
     * Where a capped fill stopped: the cells of {@code cells} with a solid neighbour that is not among them. On a hull too big for its
     * heart, these show the player how far the count got.
     */
    public static List<BlockPos> frontier(Collection<BlockPos> cells, Predicate<BlockPos> solid) {
        Set<BlockPos> in = cells instanceof Set<BlockPos> set ? set : new HashSet<>(cells);
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos cell : cells) {
            for (BlockPos step : NEIGHBOURS) {
                BlockPos next = cell.offset(step);
                if (!in.contains(next) && solid.test(next)) {
                    out.add(cell);
                    break;
                }
            }
        }
        return out;
    }
}
