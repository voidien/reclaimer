package com.voidreclaimer.relic;

import com.voidreclaimer.api.relic.RelicShape;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** A ship that fled Earth: a hollow hull along z with its nose at +z, a deck, bulkheads, seats forward, engines and fins aft. Pure. */
public final class ShipHull implements RelicShape {
    /** How far apart the bulkheads stand, and how much of a hull's length is its nose. */
    private static final int BULKHEADS = 13;
    private static final double NOSE = 0.3;
    private static final double SEATED = 0.72;
    private static final double WIDTH_SHARE = 0.13;
    private static final double LEAST_WIDTH = 2.6;
    private static final double MOST_WIDTH = 13.0;
    private static final double FLATTENED = 0.78;

    @Override
    public List<Cell> build(RandomSource random, int length) {
        int half = length / 2;
        double width = Mth.clamp(length * WIDTH_SHARE, LEAST_WIDTH, MOST_WIDTH) + random.nextDouble();
        double height = Math.max(2.4, width * FLATTENED);
        int deck = -Math.max(1, Mth.floor(height * 0.4));
        Map<BlockPos, String> cells = new LinkedHashMap<>();
        for (int z = -half; z <= half; z++) {
            double along = (z + half) / (double) Math.max(1, length);
            double taper = along < 1.0 - NOSE ? 1.0 : Math.sqrt(Math.max(0.0, 1.0 - Mth.square((along - 1.0 + NOSE) / NOSE)));
            double rx = Math.max(1.0, width * taper);
            double ry = Math.max(1.0, height * taper);
            boolean cap = z == -half || z == half;
            boolean bulkhead = (z + half) % BULKHEADS == BULKHEADS - 1 && z < half - 2;
            for (int x = -Mth.ceil(rx); x <= Mth.ceil(rx); x++) {
                for (int y = -Mth.ceil(ry); y <= Mth.ceil(ry); y++) {
                    double outer = Mth.square(x / rx) + Mth.square(y / ry);
                    if (outer > 1.0) {
                        continue;
                    }
                    boolean skin = Mth.square(x / Math.max(0.5, rx - 1.1)) + Mth.square(y / Math.max(0.5, ry - 1.1)) > 1.0;
                    BlockPos at = new BlockPos(x, y, z);
                    if (skin || cap) {
                        cells.put(at, (z + half) % BULKHEADS == 0 ? TRIM : HULL);
                    } else if (y == deck) {
                        cells.put(at, HULL);
                    } else if (y < deck || bulkhead && (Math.abs(x) > 1 || y > deck + 2)) {
                        cells.put(at, TRIM);
                    }
                }
            }
        }
        furnish(cells, random, length, half, width, deck);
        engines(cells, random, half, width, height);
        List<Cell> out = new ArrayList<>(cells.size());
        cells.forEach((at, part) -> out.add(new Cell(at, part)));
        return out;
    }

    private static void furnish(Map<BlockPos, String> cells, RandomSource random, int length, int half, double width, int deck) {
        int across = Math.max(1, Mth.floor(width) - 2);
        int front = half - Mth.floor(length * NOSE) + 1;
        for (int z = Mth.floor(length * SEATED) - half; z >= front - 1 && z > -half; z -= 2) {
            for (int x = -across; x <= across; x += 2) {
                cells.putIfAbsent(new BlockPos(x, deck + 1, z), SEAT);
            }
            if (z < front + 4 - length / 2) {
                break;
            }
        }
        int lockers = Math.max(1, length / 8);
        for (int locker = 0; locker < lockers; locker++) {
            int z = -half + 2 + random.nextInt(Math.max(1, length - 5));
            int x = random.nextBoolean() ? across : -across;
            cells.put(new BlockPos(x, deck + 1, z), LOCKER);
        }
        cells.put(new BlockPos(0, deck + 1, 0), CORE);
    }

    private static void engines(Map<BlockPos, String> cells, RandomSource random, int half, double width, double height) {
        int bells = 1 + random.nextInt(3);
        int spread = Math.max(1, Mth.floor(width / (bells + 1)));
        for (int bell = 0; bell < bells; bell++) {
            int x = (bell * 2 - bells + 1) * spread;
            int radius = Math.max(1, Mth.floor(width / (bells + 2)));
            for (int depth = 1; depth <= 3; depth++) {
                int open = radius + depth / 2;
                for (int a = -open; a <= open; a++) {
                    for (int b = -open; b <= open; b++) {
                        if (Math.max(Math.abs(a), Math.abs(b)) == open) {
                            cells.put(new BlockPos(x + a, b, -half - depth), TRIM);
                        }
                    }
                }
            }
        }
        int fin = Mth.ceil(height) + 2 + random.nextInt(3);
        for (int out = 0; out < fin; out++) {
            for (int z = -half; z < -half + fin - out; z++) {
                cells.put(new BlockPos(0, Mth.ceil(height) - 1 + out, z), HULL);
                cells.put(new BlockPos(Mth.ceil(width) - 1 + out, 0, z), HULL);
                cells.put(new BlockPos(-Mth.ceil(width) + 1 - out, 0, z), HULL);
            }
        }
    }
}
