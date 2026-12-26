package com.voidreclaimer.recycler;

import com.voidreclaimer.replicator.DustCost;

/**
 * What the Recycler does with an item, from plain facts about it (the owner's answers of 2026-12-25, {@code n1226c-recycler-*}): the config's
 * share of what the item is worth in dust, less for a worn one. Nothing but an issued part is taken for no dust, and whatever still holds
 * something, or has no worth, stays. Pure, for the unit tests; {@link Recycling} reads the facts off a stack.
 */
public final class RecycleRules {
    private RecycleRules() {}

    /** What becomes of an item. */
    public enum Outcome {
        /** Taken, for {@link Answer#dust}. */
        GIVES_DUST,
        /** Taken, for nothing: an issued part, which came free. */
        TAKEN_FOR_NOTHING,
        /** Left: something is still in it, or it could not all be read. */
        HOLDS_SOMETHING,
        /** Left: it gives no dust. */
        NO_WORTH,
        /** Left: a datapack keeps it out ({@code #void_reclaimer:never_recycled}). */
        KEPT_OUT;

        /** Whether the item is used up. */
        public boolean taken() {
            return this == GIVES_DUST || this == TAKEN_FOR_NOTHING;
        }
    }

    /** The one answer for an item, and the dust ONE of it gives: none unless it {@link Outcome#GIVES_DUST}. */
    public record Answer(Outcome outcome, DustCost dust) {
        static Answer without(Outcome outcome) {
            return new Answer(outcome, DustCost.NONE);
        }
    }

    /**
     * What the rules ask of an item.
     *
     * @param keptOut   it is in {@code #void_reclaimer:never_recycled}
     * @param holds     something is in it, or it carries what could not be read
     * @param issued    it came with a starter body
     * @param freeShell it came with a new starter shell: free too, but no issued part
     * @param worth     what one is worth by the recipes that make it ({@code DustWorth}); none when no recipe does
     * @param value     what the data map {@code salvage_value} gives for it; none when it isn't listed
     * @param condition 1 when new, down to 0 when worn out
     */
    public record Facts(boolean keptOut, boolean holds, boolean issued, boolean freeShell, DustCost worth, DustCost value, float condition) {}

    /**
     * The answer. A recipe's worth comes before the data map's value, so a listed item somebody finds a recipe for can't be made and
     * recycled at the full value; the map's value is given whole, as the Salvage Tool gives it.
     */
    public static Answer answer(Facts facts, float share) {
        if (facts.keptOut()) {
            return Answer.without(Outcome.KEPT_OUT);
        }
        if (facts.holds()) {
            return Answer.without(Outcome.HOLDS_SOMETHING);
        }
        if (facts.issued()) {
            return Answer.without(Outcome.TAKEN_FOR_NOTHING);
        }
        if (facts.freeShell()) {
            return Answer.without(Outcome.NO_WORTH);
        }
        DustCost whole = facts.worth().total() > 0f ? facts.worth().scale(share) : facts.value();
        DustCost dust = whole.scale(Math.clamp(facts.condition(), 0f, 1f));
        return dust.total() > 0f ? new Answer(Outcome.GIVES_DUST, dust) : Answer.without(Outcome.NO_WORTH);
    }
}
