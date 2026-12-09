package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * When a {@code scene} is built after its player arrived ({@link SceneArrival}, idea t1122d-scene-arrive-first): at once when the chunks are
 * loaded, on the first tick they are, or after the longest wait with a word said first; one request per asker; and one that fails stops no other.
 */
class SceneArrivalTest {
    @BeforeEach
    @AfterEach
    void forgetEverything() {
        SceneArrival.clear();
    }

    @Test
    void theVerdictIsBuildOnceLoadedAndGiveUpAfterTheLongestWait() {
        assertEquals(SceneArrival.BUILD, SceneArrival.verdict(true, 0));
        assertEquals(SceneArrival.WAIT, SceneArrival.verdict(false, 0));
        assertEquals(SceneArrival.WAIT, SceneArrival.verdict(false, SceneArrival.MOST_TICKS - 1));
        assertEquals(SceneArrival.GIVE_UP, SceneArrival.verdict(false, SceneArrival.MOST_TICKS));
        assertEquals(SceneArrival.BUILD, SceneArrival.verdict(true, SceneArrival.MOST_TICKS + 50), "loaded at the last moment is built, not given up on");
    }

    @Test
    void theBigRingWaitsForMoreChunksThanTheOthers() {
        assertEquals(SceneArrival.RADIUS, SceneArrival.radiusFor("ring"));
        assertEquals(SceneArrival.RADIUS, SceneArrival.radiusFor("arena"));
        assertEquals(SceneArrival.BIG_RING_RADIUS, SceneArrival.radiusFor("bigring"));
        assertTrue(SceneArrival.BIG_RING_RADIUS * 16 > 79 + 2, "the big ring's wall is within the chunks waited for");
        assertTrue(SceneArrival.BIG_RING_RADIUS * 16 > SceneArrival.BIG_RING_BOX,
                "the big ring's box at its widest (" + SceneArrival.BIG_RING_BOX + " blocks out) reaches past the " + SceneArrival.BIG_RING_RADIUS
                        + " chunks waited for: Sable unloads the ring as it turns");
    }

    @Test
    void aSceneWhoseChunksAreLoadedIsBuiltAtOnce() {
        List<String> said = new ArrayList<>();
        assertTrue(SceneArrival.whenLoaded("a", () -> true, () -> said.add("built"), () -> said.add("gave up")));
        assertEquals(List.of("built"), said);
        assertFalse(SceneArrival.waiting("a"), "a built scene still waits");
    }

    @Test
    void aSceneWhoseChunksAreNotLoadedWaitsAndIsBuiltOnTheFirstTickTheyAre() {
        AtomicBoolean loaded = new AtomicBoolean();
        List<String> said = new ArrayList<>();
        assertFalse(SceneArrival.whenLoaded("a", loaded::get, () -> said.add("built"), () -> said.add("gave up")));
        assertTrue(SceneArrival.waiting("a"));
        for (int tick = 0; tick < 5; tick++) {
            SceneArrival.tick();
        }
        assertEquals(List.of(), said, "built before its chunks were loaded");
        loaded.set(true);
        SceneArrival.tick();
        assertEquals(List.of("built"), said);
        SceneArrival.tick();
        SceneArrival.tick();
        assertEquals(List.of("built"), said, "built more than once");
        assertFalse(SceneArrival.waiting("a"));
    }

    @Test
    void aSceneWhoseChunksNeverLoadAreBuiltAnywayAfterTheLongestWaitWithAWordFirst() {
        List<String> said = new ArrayList<>();
        SceneArrival.whenLoaded("a", () -> false, () -> said.add("built"), () -> said.add("gave up"));
        for (int tick = 0; tick < SceneArrival.MOST_TICKS; tick++) {
            SceneArrival.tick();
        }
        assertEquals(List.of(), said, "gave up after " + SceneArrival.MOST_TICKS + " ticks and not at the " + (SceneArrival.MOST_TICKS + 1) + "th");
        SceneArrival.tick();
        assertEquals(List.of("gave up", "built"), said);
        assertFalse(SceneArrival.waiting("a"));
    }

    @Test
    void aSecondRequestFromTheSameAskerTakesThePlaceOfTheFirst() {
        AtomicBoolean loaded = new AtomicBoolean();
        List<String> said = new ArrayList<>();
        SceneArrival.whenLoaded("a", loaded::get, () -> said.add("first"), () -> said.add("first gave up"));
        SceneArrival.whenLoaded("a", loaded::get, () -> said.add("second"), () -> said.add("second gave up"));
        loaded.set(true);
        SceneArrival.tick();
        assertEquals(List.of("second"), said);
    }

    @Test
    void twoAskersWaitSideBySide() {
        AtomicBoolean first = new AtomicBoolean();
        AtomicBoolean second = new AtomicBoolean();
        List<String> said = new ArrayList<>();
        SceneArrival.whenLoaded("a", first::get, () -> said.add("a"), () -> {});
        SceneArrival.whenLoaded("b", second::get, () -> said.add("b"), () -> {});
        second.set(true);
        SceneArrival.tick();
        assertEquals(List.of("b"), said);
        assertTrue(SceneArrival.waiting("a") && !SceneArrival.waiting("b"));
        first.set(true);
        SceneArrival.tick();
        assertEquals(List.of("b", "a"), said);
    }

    @Test
    void aSceneThatFailsToBuildStopsNoOtherAndIsForgotten() {
        List<String> said = new ArrayList<>();
        AtomicBoolean loaded = new AtomicBoolean();
        SceneArrival.whenLoaded("a", loaded::get, () -> {
            throw new IllegalStateException("a scene that broke");
        }, () -> {});
        SceneArrival.whenLoaded("b", loaded::get, () -> said.add("b"), () -> {});
        loaded.set(true);
        SceneArrival.tick();
        assertEquals(List.of("b"), said, "a scene that failed stopped the next one");
        assertFalse(SceneArrival.waiting("a"), "a scene that failed is waiting still");
    }

    @Test
    void clearForgetsWhatWaits() {
        List<String> said = new ArrayList<>();
        SceneArrival.whenLoaded("a", () -> false, () -> said.add("built"), () -> {});
        SceneArrival.clear();
        SceneArrival.tick();
        assertEquals(List.of(), said);
        assertFalse(SceneArrival.waiting("a"));
    }

    @Test
    void aPlayerWhoHadToBeMovedWaitsTheGraceTicksAfterTheChunksAreLoaded() {
        int[] asks = {0};
        BooleanSupplier chunks = () -> ++asks[0] >= 3; // loaded from the third tick
        BooleanSupplier ready = SceneArrival.afterGrace(chunks, false);
        int readyAt = 0;
        for (int i = 1; i <= 3 + SceneArrival.GRACE_TICKS + 5 && readyAt == 0; i++) {
            if (ready.getAsBoolean()) {
                readyAt = i;
            }
        }
        assertEquals(3 + SceneArrival.GRACE_TICKS - 1, readyAt, "ready on the GRACE_TICKS-th tick the chunks were loaded, not before");
    }

    @Test
    void aPlayerAlreadyThereWaitsForNothingButTheChunks() {
        boolean[] loaded = {false};
        BooleanSupplier ready = SceneArrival.afterGrace(() -> loaded[0], true);
        assertFalse(ready.getAsBoolean());
        loaded[0] = true;
        assertTrue(ready.getAsBoolean());
    }

    @Test
    void ticksWithTheChunksNotLoadedDoNotCountTowardTheGrace() {
        boolean[] loaded = {true};
        BooleanSupplier ready = SceneArrival.afterGrace(() -> loaded[0], false);
        for (int i = 0; i < SceneArrival.GRACE_TICKS - 1; i++) {
            assertFalse(ready.getAsBoolean());
        }
        loaded[0] = false;
        assertFalse(ready.getAsBoolean(), "a chunk that went away is not a tick of the grace");
        loaded[0] = true;
        assertTrue(ready.getAsBoolean(), "the last tick of the grace, the chunks loaded again");
    }

    @Test
    void chunksThatLoadLateStillGetTheirWholeGraceBeforeTheLongestWaitRunsOut() {
        int late = SceneArrival.MOST_TICKS - 20; // as in the full CI of 669b8e978: the chunks loaded about 176 ticks after the command
        int[] ticks = {0};
        BooleanSupplier ready = SceneArrival.afterGrace(() -> ticks[0] >= late, false);
        List<String> gaveUp = new ArrayList<>();
        AtomicBoolean built = new AtomicBoolean();
        assertFalse(SceneArrival.whenLoaded("late", ready, () -> built.set(true), () -> gaveUp.add("late")));
        int builtAt = -1;
        for (ticks[0] = 1; ticks[0] <= late + SceneArrival.GRACE_TICKS + 5 && builtAt < 0; ticks[0]++) {
            SceneArrival.tick();
            if (built.get()) {
                builtAt = ticks[0];
            }
        }
        assertEquals(late + SceneArrival.GRACE_TICKS - 1, builtAt, "built at the end of its grace, not when the longest wait ran out");
        assertTrue(gaveUp.isEmpty(), "the chunks loaded within the longest wait, so nothing gave up: " + gaveUp);
    }
}
