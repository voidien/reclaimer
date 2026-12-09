package com.voidreclaimer.relic;

import com.voidreclaimer.api.relic.RelicShape;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Rotation;

/**
 * The graveyard (relic-graveyard): the fleet of those who fled, lost together. A flagship at the middle and {@link #FEWEST} to
 * {@link #MOST} more hulls ({@link ShipHull}) scattered round it out to {@code length} blocks across the plane, each turned its own way.
 * One relic: only the flagship keeps its data core (the others' cores are gone, their places hull), so its region's beacon goes dark as
 * any wreck's does. Every hull keeps its lockers. Pure.
 */
public final class Graveyard implements RelicShape {
    /** How many hulls lie round the flagship. */
    public static final int FEWEST = 5;
    public static final int MOST = 9;
    /** The hulls' lengths: the flagship the longest. */
    public static final int SHORTEST_HULL = 14;
    public static final int LONGEST_HULL = 34;
    /** How far a hull lies above or below the flagship, at most. */
    public static final int RISE = 10;
    /** The fewest blocks across the plane a graveyard spreads, whatever length its design asks. */
    public static final int LEAST_SPREAD = 40;
    private static final int TRIES = 12;

    private final ShipHull hull = new ShipHull();

    @Override
    public List<Cell> build(RandomSource random, int length) {
        int spread = Math.max(LEAST_SPREAD, length);
        Map<BlockPos, String> cells = new LinkedHashMap<>();
        List<BlockPos> centres = new ArrayList<>();
        place(cells, centres, BlockPos.ZERO, Rotation.NONE, hull.build(random, LONGEST_HULL), true);
        int count = FEWEST + random.nextInt(MOST - FEWEST + 1);
        for (int i = 0; i < count; i++) {
            int hullLength = SHORTEST_HULL + random.nextInt(LONGEST_HULL - SHORTEST_HULL);
            BlockPos centre = spot(random, spread, centres, i, count);
            place(cells, centres, centre, Rotation.values()[random.nextInt(Rotation.values().length)], hull.build(random, hullLength), false);
        }
        List<Cell> out = new ArrayList<>(cells.size());
        cells.forEach((at, part) -> out.add(new Cell(at, part)));
        return out;
    }

    /** A hull's middle: round the ring of slots, out from a third of the spread to all of it, kept a hull's length from every other. */
    private static BlockPos spot(RandomSource random, int spread, List<BlockPos> centres, int slot, int slots) {
        BlockPos best = null;
        double bestRoom = -1;
        for (int attempt = 0; attempt < TRIES; attempt++) {
            double angle = (slot + random.nextDouble()) * 2 * Math.PI / slots;
            double out = spread * (0.35 + 0.65 * random.nextDouble());
            BlockPos at = new BlockPos((int) Math.round(out * Math.cos(angle)), random.nextInt(2 * RISE + 1) - RISE, (int) Math.round(out * Math.sin(angle)));
            double room = centres.stream().mapToDouble(other -> Math.sqrt(other.distSqr(at))).min().orElse(Double.MAX_VALUE);
            if (room > bestRoom) {
                best = at;
                bestRoom = room;
            }
            if (room >= LONGEST_HULL) {
                break;
            }
        }
        return best;
    }

    private static void place(Map<BlockPos, String> cells, List<BlockPos> centres, BlockPos centre, Rotation turn, List<Cell> hull, boolean flagship) {
        centres.add(centre);
        for (Cell cell : hull) {
            String part = !flagship && CORE.equals(cell.part()) ? HULL : cell.part();
            cells.putIfAbsent(centre.offset(cell.at().rotate(turn)), part);
        }
    }
}
