package com.voidreclaimer.blackhole;

import com.voidreclaimer.api.relic.RelicShape;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import javax.annotation.Nullable;

/**
 * The broken ring of the earlier minds round a black hole (blackhole-ring): whether a hole has one, and where its pieces lie, all from the
 * world's seed and the hole's region, so every chunk agrees. A ring lies flat at the hole's height, {@link #RADIUS} edge radii out, past
 * the inner band that tears vessels apart; it is {@link #FEWEST} to {@link #MOST} curved pieces with gaps between them, each three blocks
 * across and two high, a casing girder with a row of arrays on top. One piece holds a data core with a locker beside it. Config-free, so
 * the unit tests reach it.
 */
public final class BlackHoleRing {
    /** How far out the ring lies, in edge radii: past the inner band (2 by default) and well inside the reach. */
    public static final double RADIUS = 4.0;
    /** The fewest and most pieces a ring is broken into. */
    public static final int FEWEST = 8;
    public static final int MOST = 14;
    /** The share of each piece's slot round the ring that is a gap. */
    public static final double GAP = 0.45;
    /** Half a piece's width across the ring, in blocks: a piece is this many blocks either side of the ring's line. */
    public static final int HALF_WIDTH = 1;
    private static final long SALT = 0x51A7_C0DE_0F_41_6E5L;

    private BlackHoleRing() {}

    /**
     * A piece of the ring: the angles it runs between, in radians from east toward south, and whether it holds the core.
     */
    public record Piece(double from, double to, boolean core) {}

    /** A ring round a hole centred at {@code x, y, z}, {@code radius} blocks out to its line. */
    public record Ring(double x, double y, double z, double radius, List<Piece> pieces) {
        /** Whether any block of the ring can lie in the columns {@code minX..maxX}, {@code minZ..maxZ}. */
        public boolean reaches(int minX, int minZ, int maxX, int maxZ) {
            double nearX = Math.max(minX, Math.min(x, maxX + 1.0));
            double nearZ = Math.max(minZ, Math.min(z, maxZ + 1.0));
            double nearest = Math.hypot(nearX - x, nearZ - z);
            double farX = Math.max(Math.abs(minX - x), Math.abs(maxX + 1.0 - x));
            double farZ = Math.max(Math.abs(minZ - z), Math.abs(maxZ + 1.0 - z));
            double farthest = Math.hypot(farX, farZ);
            return nearest <= radius + HALF_WIDTH + 1 && farthest >= radius - HALF_WIDTH - 1;
        }
    }

    /** A block of the ring and its part ({@link RelicShape#HULL}, {@link RelicShape#ARRAY}, {@link RelicShape#CORE} or {@link RelicShape#LOCKER}). */
    public record Cell(int x, int y, int z, String part) {}

    /**
     * The ring round the hole of region {@code regionX, regionZ}, or null if that hole has none: a share {@code share} of holes have one.
     *
     * @param edge the hole's edge radius in blocks, as its kind gives it with no saved mass, so it is the same before and after the hole
     *             is found
     */
    @Nullable
    public static Ring of(long worldSeed, int regionX, int regionZ, double x, double y, double z, double edge, double share) {
        Random random = new Random(worldSeed ^ SALT ^ regionX * 341_873_128_712L ^ regionZ * 132_897_987_541L);
        if (!(random.nextDouble() < share) || edge <= 0) {
            return null;
        }
        int count = FEWEST + random.nextInt(MOST - FEWEST + 1);
        int core = random.nextInt(count);
        double slot = 2 * Math.PI / count;
        double start = random.nextDouble() * slot;
        List<Piece> pieces = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            double length = slot * (1 - GAP) * (0.6 + 0.4 * random.nextDouble());
            double from = start + i * slot + random.nextDouble() * (slot * (1 - GAP) - length);
            pieces.add(new Piece(from, from + length, i == core));
        }
        return new Ring(x, y, z, RADIUS * edge, List.copyOf(pieces));
    }

    /** The ring's blocks in the columns {@code minX..maxX}, {@code minZ..maxZ}, each once. */
    public static List<Cell> cells(Ring ring, int minX, int minZ, int maxX, int maxZ) {
        Map<Long, Cell> cells = new LinkedHashMap<>();
        int floor = (int) Math.floor(ring.y());
        for (Piece piece : ring.pieces()) {
            double step = 0.4 / (ring.radius() + HALF_WIDTH);
            for (double angle = piece.from(); angle <= piece.to(); angle += step) {
                double cos = Math.cos(angle);
                double sin = Math.sin(angle);
                for (int across = -HALF_WIDTH; across <= HALF_WIDTH; across++) {
                    int x = (int) Math.floor(ring.x() + (ring.radius() + across) * cos);
                    int z = (int) Math.floor(ring.z() + (ring.radius() + across) * sin);
                    if (x < minX || x > maxX || z < minZ || z > maxZ) {
                        continue;
                    }
                    put(cells, x, floor, z, RelicShape.HULL, false);
                    put(cells, x, floor + 1, z, across == 0 ? RelicShape.ARRAY : RelicShape.HULL, false);
                }
            }
        }
        Cell core = core(ring);
        if (core != null && core.x() >= minX && core.x() <= maxX && core.z() >= minZ && core.z() <= maxZ) {
            put(cells, core.x(), core.y(), core.z(), RelicShape.CORE, true);
            put(cells, core.x(), core.y() + 1, core.z(), RelicShape.LOCKER, true);
        }
        return new ArrayList<>(cells.values());
    }

    /** The ring's core block (the locker stands on it), in the middle of the piece that holds it, or null for a ring with no core piece. */
    @Nullable
    public static Cell core(Ring ring) {
        for (Piece piece : ring.pieces()) {
            if (piece.core()) {
                double middle = (piece.from() + piece.to()) / 2;
                int x = (int) Math.floor(ring.x() + ring.radius() * Math.cos(middle));
                int z = (int) Math.floor(ring.z() + ring.radius() * Math.sin(middle));
                return new Cell(x, (int) Math.floor(ring.y()), z, RelicShape.CORE);
            }
        }
        return null;
    }

    private static void put(Map<Long, Cell> cells, int x, int y, int z, String part, boolean over) {
        long key = ((long) x & 0x3FF_FFFFL) << 38 | ((long) z & 0x3FF_FFFFL) << 12 | (y & 0xFFFL);
        if (over) {
            cells.put(key, new Cell(x, y, z, part));
        } else {
            cells.putIfAbsent(key, new Cell(x, y, z, part));
        }
    }
}
