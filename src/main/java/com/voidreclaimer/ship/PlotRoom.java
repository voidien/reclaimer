package com.voidreclaimer.ship;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Room for something many blocks across aboard a ship. Sable keeps a chunk of a ship's plot only where a block of the ship is within two blocks of
 * it, and makes the next one as a block is set that near. Until then the chunk is not loaded, reads as air and takes no block: a part that reaches
 * further has to grow into it from the hull.
 */
public final class PlotRoom {
    private PlotRoom() {}

    /** Whether a block can stand at {@code pos} as far as chunks go: in a loaded one, or in the plot of a ship that is here, made or not made yet. */
    public static boolean isOpen(Level level, BlockPos pos) {
        return level.isLoaded(pos) || Ships.shipAt(level, pos) != null;
    }

    /**
     * Sets {@code blocks} in rounds, each block that could not be set tried again after the others, until all stand or a round sets none.
     *
     * @param set sets one, and says whether it stands
     * @return those that could not be set
     */
    public static <T> Map<BlockPos, T> fill(Map<BlockPos, T> blocks, BiPredicate<BlockPos, T> set) {
        Map<BlockPos, T> left = new LinkedHashMap<>(blocks);
        int before;
        do {
            before = left.size();
            left.entrySet().removeIf(each -> set.test(each.getKey(), each.getValue()));
        } while (!left.isEmpty() && left.size() < before);
        return left;
    }
}
