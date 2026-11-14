package com.voidreclaimer.component;

/**
 * Where components turn up in wrecks (the owner's answers of 2026-11-05: "wrecks hold them as loot", weighted by tier; the Salvage Tool
 * still gives dust and scrap). Pure, so the loot tables' datagen and the unit tests share one rule.
 *
 * <p>A wreck has a rank, 1 for a small one to 4 for a huge one. A kind of tier {@code t} turns up in wrecks of rank {@code t} and up, and
 * the further a wreck is above it, the more of the wreck's loot it makes: so the first kinds (plates, motors and circuits) are in every
 * wreck and the late ones (a power cell, a superconductor) only in the bigger, richer ones, as the wrecks are far out.
 */
public final class ComponentLoot {
    public static final int SMALL = 1;
    public static final int MEDIUM = 2;
    public static final int LARGE = 3;
    public static final int HUGE = 4;

    private ComponentLoot() {}

    /** Whether a kind of this tier can be in a wreck of this rank. */
    public static boolean appears(int tier, int rank) {
        return tier <= rank;
    }

    /** The loot weight of a kind of this tier in a wreck of this rank: 0 when it is not in one that small. */
    public static int weight(int tier, int rank) {
        return appears(tier, rank) ? rank - tier + 1 : 0;
    }

    /** The most of a kind of this tier one roll gives: 3 of a first kind, 2 of the next, then 1. */
    public static int most(int tier) {
        return Math.max(1, 4 - tier);
    }
}
