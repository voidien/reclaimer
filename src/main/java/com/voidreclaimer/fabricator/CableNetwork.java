package com.voidreclaimer.fabricator;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * The run of Storage Link Cables a Fabricator's storage link travels along (the owner's idea of 2026-11-16, {@code b1116-storage-cable}):
 * the cables that touch a start, and every cable that touches one of those on a face, as far as {@code limit} cables. Pure: whether a
 * place holds a cable is the caller's answer, so the walk is tested without a world.
 */
public final class CableNetwork {
    private CableNetwork() {}

    /** The cables reached, nearest first (the order the walk met them), and whether more lay beyond {@code limit} and were left out. */
    public record Walk(List<BlockPos> cables, boolean truncated) {
        public static final Walk NONE = new Walk(List.of(), false);
    }

    /**
     * Walks from each of {@code starts} (the cables touching a Fabricator, or the one cable a script asks about) over cables that touch on
     * a face. A start that is not a cable is ignored. At most {@code limit} cables are kept; if the run goes on past them, {@code truncated}
     * is true, so a reader can say the link stopped short.
     */
    public static Walk walk(Collection<BlockPos> starts, Predicate<BlockPos> isCable, int limit) {
        List<BlockPos> found = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        boolean truncated = false;
        for (BlockPos start : starts) {
            BlockPos at = start.immutable();
            if (seen.add(at) && isCable.test(at)) {
                if (found.size() < limit) {
                    found.add(at);
                    queue.add(at);
                } else {
                    truncated = true;
                }
            }
        }
        while (!queue.isEmpty()) {
            BlockPos from = queue.poll();
            for (Direction side : Direction.values()) {
                BlockPos next = from.relative(side);
                if (!seen.add(next) || !isCable.test(next)) {
                    continue;
                }
                if (found.size() < limit) {
                    found.add(next);
                    queue.add(next);
                } else {
                    truncated = true;
                }
            }
        }
        return found.isEmpty() && !truncated ? Walk.NONE : new Walk(List.copyOf(found), truncated);
    }
}
