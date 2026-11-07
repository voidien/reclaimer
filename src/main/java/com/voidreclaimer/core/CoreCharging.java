package com.voidreclaimer.core;

import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.replicator.WhyNot;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Pure Backup Core charge rules. */
public final class CoreCharging {
    public static final int MAX_CHARGES = 3;
    /** Dust for one instant charge. */
    public static final DustCost CHARGE_COST = DustCost.of(10, 10, 0, 0);

    private CoreCharging() {}

    public static final int FULL_SKY_LIGHT = 15;

    /**
     * Sunlight trickle for one update. Progress counts light-ticks (ticks × sky light level), so dim light charges
     * proportionally slower without rounding drift.
     *
     * @param charges  current charges
     * @param progress accumulated light-ticks toward the next charge
     * @param ticks    ticks since the last update
     * @param skyLight effective sky light 0..15 (deep space's distant sun gives 10)
     * @param needed   ticks per charge at full light
     */
    public static State sunTick(int charges, int progress, int ticks, int skyLight, int needed) {
        if (charges >= MAX_CHARGES) {
            return new State(MAX_CHARGES, 0);
        }
        long next = (long) progress + (long) ticks * Math.max(0, Math.min(FULL_SKY_LIGHT, skyLight));
        long neededLight = (long) needed * FULL_SKY_LIGHT;
        if (next >= neededLight) {
            return new State(charges + 1, (int) Math.min(next - neededLight, neededLight - 1));
        }
        return new State(charges, (int) next);
    }

    /** Fraction 0..1 of the way to the next charge. */
    public static float fraction(int progress, int needed) {
        return Math.min(1f, progress / (float) ((long) needed * FULL_SKY_LIGHT));
    }

    /**
     * Why the core screen's Charge button is grey, or empty when it isn't (docs/design/ui.md, "Why not"): every charge is full, or the dust
     * is short, said as the Replicator says it ("Needs 4 more Metallic."). {@code kinds} is the price's kinds in order, {@code capacity}
     * how much of each kind the body holds.
     */
    public static Optional<Component> whyNoCharge(int charges, List<ResourceLocation> kinds, DustData dust, float capacity,
            Function<ResourceLocation, Component> kindName) {
        if (charges >= MAX_CHARGES) {
            return Optional.of(Component.translatable("screen.void_reclaimer.core.full", MAX_CHARGES));
        }
        return WhyNot.of(false, CHARGE_COST, kinds, dust, capacity, kindName, List.of());
    }

    /**
     * Why the sunlight bar is still, or empty while it fills: no sky light reaches the core ({@code skyLight} is what {@link #sunTick} is
     * given). A full core's bar is still too, but the charge line already says it is full.
     */
    public static Optional<Component> whyNoSun(int charges, int skyLight) {
        return charges < MAX_CHARGES && skyLight <= 0 ? Optional.of(Component.translatable("screen.void_reclaimer.core.dark")) : Optional.empty();
    }

    /** @param progress light-ticks toward the next charge */
    public record State(int charges, int progress) {}
}
