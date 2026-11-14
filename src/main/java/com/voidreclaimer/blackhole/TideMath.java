package com.voidreclaimer.blackhole;

import java.util.function.BooleanSupplier;
import java.util.function.IntPredicate;
import java.util.function.IntToDoubleFunction;

/**
 * What a black hole's inner band spends on a vessel's blocks in one look ({@link BlackHoleTides}), config-free so it can be unit-tested:
 * each block costs one of the band's tears up to a set hardness and more the harder it is, so a hard hull holds longer and shields the
 * blocks behind it (the owner's answer of 2026-11-14, "harder blocks hold longer").
 */
public final class TideMath {
    private TideMath() {}

    /** What one look broke, and what it still owes, carried to the next. */
    public record Spent(int broken, double owed) {}

    /**
     * How many of the band's tears breaking a block of {@code hardness} costs: one up to {@code scale}, {@code hardness / scale} for a
     * harder one, so a block twice as hard as the scale holds twice as long. A scale of 0 or less makes every block cost one, whatever its
     * hardness.
     */
    public static double cost(double hardness, double scale) {
        return scale > 0 ? Math.max(1.0, hardness / scale) : 1.0;
    }

    /**
     * Spends {@code owed} tears on the {@code count} blocks in line, the nearest the black hole first. A block costs {@code cost} of its
     * place in line. One the owed cannot pay for yet holds, and the blocks behind it wait for it: the look ends there and the owed is
     * carried whole, under that block's cost. One the owed can pay for is broken by {@code breaks}, which says false when it was kept (an
     * addon keeps it, or it is gone already) and then costs nothing, and the next is tried. The look also ends after {@code most} blocks
     * are broken, at the end of the line or when {@code stop} says so (the vessel is gone); then only the owed's part under one tear is
     * carried, as before hardness counted.
     */
    public static Spent spend(double owed, int count, IntToDoubleFunction cost, IntPredicate breaks, int most, BooleanSupplier stop) {
        int broken = 0;
        for (int i = 0; i < count && broken < most && !stop.getAsBoolean(); i++) {
            double price = cost.applyAsDouble(i);
            if (owed < price) {
                return new Spent(broken, owed);
            }
            if (breaks.test(i)) {
                owed -= price;
                broken++;
            }
        }
        return new Spent(broken, owed - Math.floor(owed));
    }
}
