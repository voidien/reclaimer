package com.voidreclaimer.recycler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.recycler.RecycleRules.Answer;
import com.voidreclaimer.recycler.RecycleRules.Outcome;
import com.voidreclaimer.recycler.RecyclerWork.Verdict;
import com.voidreclaimer.replicator.DustCost;
import org.junit.jupiter.api.Test;

/** What a Recycler does with the item in its slot, and which reason it gives first ({@link RecyclerWork}). */
class RecyclerWorkTest {
    private static final DustCost DUST = DustCost.of(3f, 1f, 0f, 0f);
    private static final Answer GIVES = new Answer(Outcome.GIVES_DUST, DUST), ISSUED = Answer.without(Outcome.TAKEN_FOR_NOTHING);

    private static String refused(Answer answer, boolean cancelled, DustCost dust) {
        return RecyclerWork.verdict(answer, cancelled, dust, 10f).refused();
    }

    @Test
    void whatTheRulesLeaveStaysWhateverAnybodySays() {
        assertEquals("holds_something", refused(Answer.without(Outcome.HOLDS_SOMETHING), false, DUST));
        assertEquals("no_worth", refused(Answer.without(Outcome.NO_WORTH), false, DUST));
        assertEquals("kept_out", refused(Answer.without(Outcome.KEPT_OUT), true, DUST));
    }

    @Test
    void onlyAnIssuedPartIsTakenForNoDust() {
        assertEquals(new Verdict(null, DUST), RecyclerWork.verdict(GIVES, false, DUST, 10f));
        assertEquals(RecyclerWork.REFUSED, refused(GIVES, true, DUST));
        assertEquals(RecyclerWork.REFUSED, refused(GIVES, false, DustCost.NONE));
        assertEquals(new Verdict(null, DustCost.NONE), RecyclerWork.verdict(ISSUED, false, DustCost.NONE, 10f));
        assertEquals(RecyclerWork.REFUSED, refused(ISSUED, true, DustCost.NONE));
    }

    @Test
    void dustNoEmptyTankCouldHoldIsAReasonOfItsOwn() {
        assertEquals(RecyclerWork.TOO_MUCH, RecyclerWork.verdict(GIVES, false, DUST, 2f).refused());
        assertTrue(RecyclerWork.verdict(GIVES, false, DUST, 3f).taken());
    }

    @Test
    void itSaysTheFirstReasonThatHolds() {
        Verdict takes = new Verdict(null, DUST), issued = new Verdict(null, DustCost.NONE), leaves = new Verdict("no_worth", DustCost.NONE);
        assertEquals("disabled", RecyclerWork.status(false, false, leaves, () -> true, false, false));
        assertEquals("switched_off", RecyclerWork.status(true, false, leaves, () -> true, false, false));
        assertEquals("empty", RecyclerWork.status(true, true, null, () -> true, false, false));
        assertEquals("no_worth", RecyclerWork.status(true, true, leaves, () -> true, false, false));
        assertEquals("redstone", RecyclerWork.status(true, true, takes, () -> true, false, false));
        assertEquals("full", RecyclerWork.status(true, true, takes, () -> false, false, false));
        assertEquals("no_power", RecyclerWork.status(true, true, takes, () -> false, true, false));
        assertEquals("recycling", RecyclerWork.status(true, true, takes, () -> false, true, true));
        assertEquals("taking_issued", RecyclerWork.status(true, true, issued, () -> false, true, true));
    }

    @Test
    void itHoldsPowerForFortyItems() {
        assertEquals(96_000, RecyclerWork.capacity(60, 40));
        assertEquals(Integer.MAX_VALUE, RecyclerWork.capacity(1_000_000, 72_000));
    }
}
