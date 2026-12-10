package com.voidreclaimer.control;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * The carriers a world-standing station's grid follows past its own blocks (Grid part 2a, the owner's answer {@code n1203g-cp2-joins-scope}):
 * blocks in {@code #void_reclaimer:grid_carriers} (cables, conduit, Create's belts, chutes, funnels and depots) that touch the station on a
 * face, every carrier that touches one of those on a face, and the blocks those carriers touch on a face. Pure, as
 * {@code fabricator/CableNetwork} is: whether a place holds a carrier is the caller's answer, which also says no for a place whose chunk is
 * not loaded, so the walk stops at the loaded area's edge and is tested without a world. Each place is asked about once. Joins across a
 * gap ({@code api.control.GridJoin}, Grid part 2b) are followed too, the same way.
 */
public final class CarrierWalk {
    /** The most carriers one walk follows past a station's own blocks. */
    public static final int LIMIT = 4096;

    private CarrierWalk() {}

    /**
     * One walk: the carriers reached outside the station, nearest first; the places outside the station and off the walk that a carrier
     * touches on a face (the station's own carriers included), in the order met, for the caller to read for block entities; and whether
     * more carriers lay past {@code limit} and were left out.
     */
    public record Walk(List<BlockPos> carriers, Set<BlockPos> touched, boolean truncated) {
        public static final Walk NONE = new Walk(List.of(), Set.of(), false);

        public Walk {
            carriers = List.copyOf(carriers);
            touched = java.util.Collections.unmodifiableSet(new LinkedHashSet<>(touched));
        }
    }

    /**
     * Walks out from {@code station} (the cells of the station's own fill) over carriers that touch on a face, keeping at most
     * {@code limit} carriers; if the run goes on past them, {@code truncated} is true. No joins across a gap.
     */
    public static Walk walk(Set<BlockPos> station, Predicate<BlockPos> isCarrier, int limit) {
        return walk(station, isCarrier, at -> List.of(), limit);
    }

    /**
     * Walks out from {@code station} over carriers that touch on a face and over joins across a gap (Grid part 2b, {@code api.control.GridJoin}):
     * {@code joins} gives the places a place is joined to (a chain conveyor's other ends), asked once of every station cell and every place
     * walked; a place joined to is walked as a carrier is, whether it is one or not, so the blocks it touches on a face are reached and the
     * carriers and joins it has are followed. It counts toward {@code limit} and stands in {@code carriers}. Whether a joined place's chunk
     * is loaded is the caller's answer: {@code joins} leaves out a place it may not read.
     */
    public static Walk walk(Set<BlockPos> station, Predicate<BlockPos> isCarrier, Function<BlockPos, ? extends Collection<BlockPos>> joins, int limit) {
        Map<BlockPos, Boolean> asked = new HashMap<>();
        Predicate<BlockPos> carrier = at -> asked.computeIfAbsent(at, isCarrier::test);
        List<BlockPos> found = new ArrayList<>();
        Set<BlockPos> walked = new java.util.HashSet<>();
        Set<BlockPos> touched = new LinkedHashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        boolean truncated = false;
        for (BlockPos cell : station) {
            boolean own = carrier.test(cell);
            for (Direction side : Direction.values()) {
                BlockPos next = cell.relative(side);
                if (station.contains(next)) {
                    continue;
                }
                if (carrier.test(next)) {
                    if (walked.contains(next)) {
                        continue;
                    }
                    if (found.size() < limit) {
                        walked.add(next);
                        found.add(next);
                        queue.add(next);
                    } else {
                        truncated = true;
                    }
                } else if (own) {
                    touched.add(next);
                }
            }
            for (BlockPos next : joins.apply(cell)) {
                truncated |= join(next.immutable(), station, walked, found, queue, limit);
            }
        }
        while (!queue.isEmpty()) {
            BlockPos from = queue.poll();
            for (Direction side : Direction.values()) {
                BlockPos next = from.relative(side);
                if (station.contains(next) || walked.contains(next)) {
                    continue;
                }
                if (!carrier.test(next)) {
                    touched.add(next);
                } else if (found.size() < limit) {
                    walked.add(next);
                    found.add(next);
                    queue.add(next);
                } else {
                    truncated = true;
                }
            }
            for (BlockPos next : joins.apply(from)) {
                truncated |= join(next.immutable(), station, walked, found, queue, limit);
            }
        }
        touched.removeAll(walked);
        return found.isEmpty() && touched.isEmpty() && !truncated ? Walk.NONE : new Walk(found, touched, truncated);
    }

    /** Takes {@code next}, a place joined across a gap, onto the walk; true if the limit left it out. */
    private static boolean join(BlockPos next, Set<BlockPos> station, Set<BlockPos> walked, List<BlockPos> found, ArrayDeque<BlockPos> queue, int limit) {
        if (station.contains(next) || walked.contains(next)) {
            return false;
        }
        if (found.size() >= limit) {
            return true;
        }
        walked.add(next);
        found.add(next);
        queue.add(next);
        return false;
    }
}
