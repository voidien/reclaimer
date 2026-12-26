package com.voidreclaimer.recycler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.recycler.RecycleRules.Facts;
import com.voidreclaimer.recycler.RecycleRules.Outcome;
import com.voidreclaimer.replicator.DustCost;
import org.junit.jupiter.api.Test;

/** What the Recycler does with an item, from plain facts about it ({@link RecycleRules}). */
class RecycleRulesTest {
    private static final DustCost TEN = DustCost.of(6f, 4f, 0f, 0f);
    private static final DustCost FOUR = DustCost.of(0f, 0f, 0f, 4f);
    private static final DustCost NONE = DustCost.NONE;

    private static Outcome outcome(Facts facts) {
        return RecycleRules.answer(facts, 0.75f).outcome();
    }

    @Test
    void anItemGivesTheShareOfItsWorthInTheDustsItWasMadeOf() {
        var answer = RecycleRules.answer(new Facts(false, false, false, false, TEN, NONE, 1f), 0.75f);
        assertEquals(Outcome.GIVES_DUST, answer.outcome());
        assertEquals(4.5f, answer.dust().get(DustKinds.METALLIC), 1e-6f);
        assertEquals(3f, answer.dust().get(DustKinds.SILICATE), 1e-6f);
    }

    @Test
    void theMapsValueIsGivenWholeAndOnlyWhereNoRecipePrices() {
        assertEquals(4f, RecycleRules.answer(new Facts(false, false, false, false, NONE, FOUR, 1f), 0.75f).dust().total(), 1e-6f);
        assertEquals(7.5f, RecycleRules.answer(new Facts(false, false, false, false, TEN, FOUR, 1f), 0.75f).dust().total(), 1e-6f);
    }

    @Test
    void aWornPartGivesLessAndOneWornOutIsNotTakenForNothing() {
        assertEquals(3f, RecycleRules.answer(new Facts(false, false, false, false, TEN, NONE, 0.4f), 0.75f).dust().total(), 1e-6f);
        assertEquals(Outcome.NO_WORTH, outcome(new Facts(false, false, false, false, TEN, NONE, 0f)));
        assertEquals(Outcome.NO_WORTH, RecycleRules.answer(new Facts(false, false, false, false, TEN, NONE, 1f), 0f).outcome());
    }

    @Test
    void onlyAnIssuedPartIsTakenForNoDust() {
        assertEquals(Outcome.TAKEN_FOR_NOTHING, outcome(new Facts(false, false, true, false, TEN, NONE, 1f)));
        assertEquals(Outcome.NO_WORTH, outcome(new Facts(false, false, false, true, TEN, NONE, 1f)));
        assertEquals(Outcome.NO_WORTH, outcome(new Facts(false, false, false, false, NONE, NONE, 1f)));
        for (Outcome outcome : Outcome.values()) {
            assertEquals(outcome == Outcome.GIVES_DUST || outcome == Outcome.TAKEN_FOR_NOTHING, outcome.taken(), outcome.name());
        }
    }

    @Test
    void whatHoldsSomethingOrIsKeptOutStaysEvenAnIssuedPart() {
        assertEquals(Outcome.HOLDS_SOMETHING, outcome(new Facts(false, true, true, false, TEN, NONE, 1f)));
        assertEquals(Outcome.KEPT_OUT, outcome(new Facts(true, true, true, false, TEN, NONE, 1f)));
        assertTrue(RecycleRules.answer(new Facts(true, false, false, false, TEN, NONE, 1f), 0.75f).dust().isFree());
        assertFalse(Outcome.HOLDS_SOMETHING.taken());
    }
}
