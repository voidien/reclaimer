package com.voidreclaimer.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** One answer per player in any window of ticks; an ask inside it waits for the window's end and is never dropped. */
class AskLimitTest {
    private static final UUID A = new UUID(1L, 1L);
    private static final UUID B = new UUID(1L, 2L);

    @Test
    void aFirstAskIsAnsweredAtOnceAndTheNextOnlyAsTheWindowEnds() {
        AskLimit limit = new AskLimit(10);
        assertTrue(limit.ask(A, 100), "a first ask waits");
        assertFalse(limit.ask(A, 103), "an ask 3 ticks after an answer is answered at once");
        assertTrue(limit.waiting(A), "the ask inside the window was dropped");
        for (long tick = 100; tick < 110; tick++) {
            assertEquals(List.of(), limit.due(tick), "the waiting ask was answered on tick " + tick + ", inside the window");
        }
        assertEquals(List.of(A), limit.due(110), "the waiting ask was not answered as the window ended");
        assertFalse(limit.waiting(A), "the ask still waits after its answer");
        assertFalse(limit.ask(A, 115), "an ask 5 ticks after the late answer is answered at once: the window counts from the last answer");
    }

    @Test
    void anAskAfterTheWholeWindowIsAnsweredAtOnce() {
        AskLimit limit = new AskLimit(10);
        assertTrue(limit.ask(A, 0));
        assertTrue(limit.ask(A, 10), "an ask 10 ticks after an answer waits");
        assertFalse(limit.waiting(A));
        AskLimit inside = new AskLimit(10);
        assertTrue(inside.ask(A, 0));
        assertFalse(inside.ask(A, 9), "an ask 9 ticks after an answer is not inside a 10-tick window");
    }

    @Test
    void manyAsksInOneWindowShareOneLateAnswer() {
        AskLimit limit = new AskLimit(10);
        assertTrue(limit.ask(A, 50));
        for (long tick = 51; tick < 60; tick++) {
            assertFalse(limit.ask(A, tick), "a second answer inside the window on tick " + tick);
            assertEquals(List.of(), limit.due(tick));
        }
        assertEquals(List.of(A), limit.due(60), "nine asks did not share one answer at the window's end");
        assertEquals(List.of(), limit.due(61), "the asks were answered twice");
        assertEquals(List.of(), limit.due(75));
    }

    @Test
    void anAskInTheTickOfAnAnswerIsThatAnswers() {
        AskLimit limit = new AskLimit(10);
        assertTrue(limit.ask(A, 20));
        assertFalse(limit.ask(A, 20), "two asks in one tick got two answers");
        assertFalse(limit.waiting(A), "the second ask of the tick waits for an answer of its own");
        assertEquals(List.of(), limit.due(30), "the tick's second ask was answered late");
        // The same after a late answer: an ask on the tick it went out is that answer's.
        assertTrue(limit.ask(A, 31));
        assertFalse(limit.ask(A, 35));
        assertEquals(List.of(A), limit.due(41));
        assertFalse(limit.ask(A, 41), "an ask in the tick of a late answer got another");
        assertFalse(limit.waiting(A), "an ask in the tick of a late answer waits for one of its own");
    }

    @Test
    void eachPlayerHasAWindowOfItsOwn() {
        AskLimit limit = new AskLimit(10);
        assertTrue(limit.ask(A, 0));
        assertTrue(limit.ask(B, 0), "one player's answer held another's back");
        assertFalse(limit.ask(A, 4));
        assertTrue(limit.waiting(A));
        assertFalse(limit.waiting(B), "one player's ask waits for another");
        assertEquals(List.of(A), limit.due(10), "a player that asked nothing more was answered again");
    }

    @Test
    void aPlayerIsLetGoOnceItsWindowEndsOrItLeaves() {
        AskLimit limit = new AskLimit(10);
        limit.ask(A, 0);
        limit.ask(B, 0);
        limit.ask(B, 5);
        assertEquals(2, limit.size());
        limit.due(10);
        assertFalse(limit.holds(A), "a player whose window ended with nothing waiting is still held");
        assertTrue(limit.holds(B), "a player answered late on this tick has a window open");
        limit.forget(B);
        assertFalse(limit.holds(B), "a player who left is still held");
        limit.ask(A, 11);
        limit.ask(A, 12);
        limit.clear();
        assertEquals(0, limit.size());
        assertEquals(List.of(), limit.due(30), "a cleared limit still answered an ask");
        assertTrue(limit.ask(A, 30), "a forgotten player waits for an answer");
    }

    @Test
    void aTickCountThatWentBackEndsTheWindow() {
        AskLimit limit = new AskLimit(10);
        assertTrue(limit.ask(A, 5_000));
        assertTrue(limit.ask(A, 3), "a new world's tick count kept the old world's window open");
    }

    @Test
    void aWindowUnderOneTickIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> new AskLimit(0));
    }

    @Test
    void aBudgetTakesItsWritesEachTickAndRefusesTheRest() {
        AskLimit.Budget budget = new AskLimit.Budget(3);
        for (int i = 0; i < 3; i++) {
            assertTrue(budget.take(A, 40), "write " + i + " of 3 in one tick was refused");
        }
        assertFalse(budget.take(A, 40), "a fourth write in one tick was taken");
        assertTrue(budget.take(B, 40), "one player's spent budget refused another's write");
        for (int i = 0; i < 3; i++) {
            assertTrue(budget.take(A, 41), "a new tick did not give the budget back: write " + i + " refused");
        }
        assertTrue(budget.take(A, 2), "a tick count that went back (another world) kept the spent count");
    }

    @Test
    void aBudgetForgetsAPlayerAndClears() {
        AskLimit.Budget budget = new AskLimit.Budget(1);
        assertTrue(budget.take(A, 7));
        assertTrue(budget.holds(A));
        budget.forget(A);
        assertFalse(budget.holds(A));
        assertTrue(budget.take(A, 7), "a forgotten player's spent write still counted");
        budget.take(B, 7);
        budget.clear();
        assertFalse(budget.holds(A) || budget.holds(B));
        assertThrows(IllegalArgumentException.class, () -> new AskLimit.Budget(0));
    }
}
