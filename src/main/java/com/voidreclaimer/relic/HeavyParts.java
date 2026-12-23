package com.voidreclaimer.relic;

import com.voidreclaimer.api.relic.RelicShape;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

/**
 * Where a built wreck's heavy parts stand (IDEA-008, {@code RelicDesign.heavyParts}): on its floor, inside it. Pure: the same cells and the
 * same random give the same spots, so every chunk of a wreck agrees.
 */
public final class HeavyParts {
    /** How far up a spot looks for the roof that makes it inside. */
    static final int ROOF_REACH = 12;

    private HeavyParts() {}

    /**
     * Up to {@code count} spots for heavy parts among {@code cells}: each empty, standing on a hull or trim cell, with a cell above it within
     * {@value #ROOF_REACH} blocks (so inside the hull, not on its back), and no two the same. Fewer when the wreck has fewer such spots.
     */
    public static List<BlockPos> spots(List<RelicShape.Cell> cells, int count, RandomSource random) {
        return spots(cells, count, random, Set.of(), null);
    }

    /**
     * As above, never at a spot of {@code clear} (a crawlspace a part would block) nor at {@code cache} (that crawlspace's locker, or null).
     * The cache's spot is passed over only when it is drawn, so every wreck whose parts never met its cache has them where it always had.
     */
    public static List<BlockPos> spots(List<RelicShape.Cell> cells, int count, RandomSource random, Set<BlockPos> clear, @Nullable BlockPos cache) {
        if (count <= 0) {
            return List.of();
        }
        Set<BlockPos> taken = new HashSet<>(cells.size() * 2);
        cells.forEach(cell -> taken.add(cell.at()));
        Set<BlockPos> floor = new LinkedHashSet<>();
        for (RelicShape.Cell cell : cells) {
            if (!RelicShape.HULL.equals(cell.part()) && !RelicShape.TRIM.equals(cell.part())) {
                continue;
            }
            BlockPos spot = cell.at().above();
            if (!taken.contains(spot) && !clear.contains(spot) && roofed(taken, spot)) {
                floor.add(spot);
            }
        }
        List<BlockPos> open = new ArrayList<>(floor);
        List<BlockPos> picked = new ArrayList<>(Math.min(count, open.size()));
        while (picked.size() < count && !open.isEmpty()) {
            BlockPos spot = open.remove(random.nextInt(open.size()));
            if (!spot.equals(cache)) {
                picked.add(spot);
            }
        }
        return picked;
    }

    private static boolean roofed(Set<BlockPos> taken, BlockPos spot) {
        for (int up = 1; up <= ROOF_REACH; up++) {
            if (taken.contains(spot.above(up))) {
                return true;
            }
        }
        return false;
    }
}
