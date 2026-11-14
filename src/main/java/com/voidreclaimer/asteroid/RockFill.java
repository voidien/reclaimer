package com.voidreclaimer.asteroid;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * The whole of a rock: every block of it joined face to face to the one a tug touches. Pure, so it is tested without a world
 * ({@code RockFillTest}).
 *
 * @param blocks the rock's blocks, the touched one first; all of it when {@code whole}, else the first {@code most} found
 * @param whole  whether that is all of the rock, which is no bigger than {@code most}
 */
public record RockFill(List<BlockPos> blocks, boolean whole) {
    /** The rock joined to {@code start}, looked for up to {@code most} blocks. A start that isn't rock gives an empty, whole fill. */
    public static RockFill of(BlockPos start, Predicate<BlockPos> rock, int most) {
        List<BlockPos> found = new ArrayList<>();
        if (!rock.test(start)) {
            return new RockFill(found, true);
        }
        Set<BlockPos> seen = new HashSet<>();
        Queue<BlockPos> next = new ArrayDeque<>();
        seen.add(start.immutable());
        next.add(start.immutable());
        while (!next.isEmpty()) {
            BlockPos block = next.poll();
            if (found.size() == most) {
                // One more block of rock than may be taken: it is too big.
                return new RockFill(found, false);
            }
            found.add(block);
            for (Direction side : Direction.values()) {
                BlockPos beside = block.relative(side);
                if (seen.add(beside) && rock.test(beside)) {
                    next.add(beside);
                }
            }
        }
        return new RockFill(found, true);
    }
}
