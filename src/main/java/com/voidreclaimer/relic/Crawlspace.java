package com.voidreclaimer.relic;

import com.voidreclaimer.api.relic.RelicShape;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

/**
 * A crawlspace only a Drone fits (IDEA-008, row n1207c-crawlspaces): a one-block hole in a wreck's floor, a one-block shaft down, and a
 * tunnel one block high and wide under the floor to a cache at its end. A Mech, two blocks tall, can't crawl along it. Pure: the same cells
 * and random give the same crawlspace.
 */
public final class Crawlspace {
    /** How long the tunnel runs before the cache, so a body that can't crawl can't reach the cache from the shaft either. */
    static final int RUN = 5;
    /** Added to a wreck's seed for its crawlspace's own random, so cutting one draws nothing from the wreck's. */
    public static final long SEED = 0x6372_6177L;

    private Crawlspace() {}

    /**
     * @param cells the wreck without the crawlspace's blocks
     * @param path  the open blocks a body crawls through, from the floor's hole down and along to the cache
     * @param cache where the cache stands, at the tunnel's end
     */
    public record Cut(List<RelicShape.Cell> cells, List<BlockPos> path, BlockPos cache) {}

    /**
     * Cuts a crawlspace into {@code cells}, or returns null if the wreck has no room for one: a floor block with open space over it under a
     * roof, and solid ground under it for the shaft and a tunnel of {@value #RUN} blocks with solid walls, floor and ceiling round it.
     */
    @Nullable
    public static Cut cut(List<RelicShape.Cell> cells, RandomSource random) {
        Map<BlockPos, String> parts = new HashMap<>(cells.size() * 2);
        cells.forEach(cell -> parts.put(cell.at(), cell.part()));
        List<BlockPos> floors = new ArrayList<>();
        for (RelicShape.Cell cell : cells) {
            if (RelicShape.HULL.equals(cell.part()) && !parts.containsKey(cell.at().above()) && roofed(parts, cell.at().above())) {
                floors.add(cell.at());
            }
        }
        List<Direction> ways = new ArrayList<>(Direction.Plane.HORIZONTAL.stream().toList());
        while (!floors.isEmpty()) {
            BlockPos floor = floors.remove(random.nextInt(floors.size()));
            int turn = random.nextInt(ways.size());
            for (int i = 0; i < ways.size(); i++) {
                Cut cut = tryCut(cells, parts, floor, ways.get((turn + i) % ways.size()));
                if (cut != null) {
                    return cut;
                }
            }
        }
        return null;
    }

    @Nullable
    private static Cut tryCut(List<RelicShape.Cell> cells, Map<BlockPos, String> parts, BlockPos floor, Direction way) {
        BlockPos shaft = floor.below();
        if (!solid(parts, shaft) || !solid(parts, shaft.below())) {
            return null;
        }
        List<BlockPos> path = new ArrayList<>();
        path.add(floor);
        path.add(shaft);
        Direction side = way.getClockWise();
        for (int step = 1; step <= RUN + 1; step++) {
            BlockPos at = shaft.relative(way, step);
            // The tunnel and the cache are cut out of solid wreck, and every block round the tunnel stays, so only a crawl goes along it.
            if (!solid(parts, at) || !solid(parts, at.above()) || !solid(parts, at.below()) || !solid(parts, at.relative(side))
                    || !solid(parts, at.relative(side.getOpposite()))) {
                return null;
            }
            if (step <= RUN) {
                path.add(at);
            }
        }
        BlockPos cache = shaft.relative(way, RUN + 1);
        if (!solid(parts, cache.relative(way))) {
            return null;
        }
        Set<BlockPos> gone = new HashSet<>(path);
        gone.add(cache);
        List<RelicShape.Cell> kept = new ArrayList<>(cells.size());
        for (RelicShape.Cell cell : cells) {
            if (!gone.contains(cell.at())) {
                kept.add(cell);
            }
        }
        return new Cut(kept, List.copyOf(path), cache);
    }

    private static boolean solid(Map<BlockPos, String> parts, BlockPos at) {
        String part = parts.get(at);
        return RelicShape.HULL.equals(part) || RelicShape.TRIM.equals(part);
    }

    private static boolean roofed(Map<BlockPos, String> parts, BlockPos spot) {
        for (int up = 1; up <= HeavyParts.ROOF_REACH; up++) {
            if (parts.containsKey(spot.above(up))) {
                return true;
            }
        }
        return false;
    }
}
