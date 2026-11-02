package com.voidreclaimer.relic;

import com.voidreclaimer.api.relic.RelicShape;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;

/** What time did to a wreck: great holes torn through it, and pieces gone all over. What {@code kept} says is kept survives. Pure. */
public final class RelicDamage {
    private static final double HOLES_PER_LENGTH = 0.34;
    private static final double SCATTER_SHARE = 0.3;
    private static final double LEAST_HOLE = 1.5;
    private static final double HOLE_SHARE = 0.17;
    private static final double HOLE_EDGE = 0.8;

    private RelicDamage() {}

    /** {@code cells} with {@code damage} done to them, from 0 for none to 1. */
    public static List<RelicShape.Cell> apply(List<RelicShape.Cell> cells, float damage, int length, RandomSource random, Predicate<String> kept) {
        if (damage <= 0f || cells.isEmpty()) {
            return cells;
        }
        record Hole(BlockPos middle, double radius) {}
        int count = 1 + Math.round(damage * length * (float) HOLES_PER_LENGTH);
        List<Hole> holes = new ArrayList<>();
        for (int hole = 0; hole < count; hole++) {
            holes.add(new Hole(cells.get(random.nextInt(cells.size())).at(), LEAST_HOLE + random.nextDouble() * length * HOLE_SHARE));
        }
        double scatter = damage * SCATTER_SHARE;
        List<RelicShape.Cell> left = new ArrayList<>(cells.size());
        for (RelicShape.Cell cell : cells) {
            double roll = random.nextDouble();
            boolean gone = roll < scatter;
            for (Hole hole : holes) {
                double along = Math.sqrt(cell.at().distSqr(hole.middle())) / hole.radius();
                gone |= along < HOLE_EDGE || along < 1.0 && roll < 0.5;
            }
            if (!gone || kept.test(cell.part())) {
                left.add(cell);
            }
        }
        return left;
    }
}
