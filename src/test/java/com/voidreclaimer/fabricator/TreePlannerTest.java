package com.voidreclaimer.fabricator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.fabricator.TreePlanner.Input;
import com.voidreclaimer.fabricator.TreePlanner.Made;
import com.voidreclaimer.fabricator.TreePlanner.Pattern;
import com.voidreclaimer.fabricator.TreePlanner.Plan;
import com.voidreclaimer.fabricator.TreePlanner.Result;
import com.voidreclaimer.fabricator.TreePlanner.Step;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** {@link TreePlanner}: which patterns run how many times, what is taken from what is held, and why a tree can't be planned. */
class TreePlannerTest {
    private final Map<String, Pattern> patterns = new HashMap<>();
    private final Map<String, Long> held = new HashMap<>();

    /** A pattern for {@code item}, named {@code recipe/item}, that makes {@code made} of it from {@code inputs}. */
    private void make(String item, int made, Input... inputs) {
        patterns.put(item, new Pattern("recipe/" + item, item, made, List.of(inputs)));
    }

    private static Input of(int count, String... items) {
        return new Input(List.of(items), count);
    }

    private static Step step(String item, int made, long runs) {
        return new Step("recipe/" + item, item, made, runs);
    }

    private Result plan(String item, long count, long maxRuns) {
        return TreePlanner.plan(item, count, patterns::get, key -> held.getOrDefault(key, 0L), maxRuns);
    }

    private Plan planned(String item, long count) {
        Result result = plan(item, count, 1_000);
        return assertInstanceOf(Result.Planned.class, result, () -> "no plan: " + result).plan();
    }

    @Test
    void aPatternWithAllItsInputsHeldRunsOnceAndTakesThem() {
        make("chest", 1, of(8, "planks"));
        held.put("planks", 8L);
        Plan plan = planned("chest", 1);
        assertEquals(List.of(step("chest", 1, 1)), plan.steps());
        assertEquals(Map.of("planks", 8L), plan.take());
        assertEquals(Map.of(), plan.surplus());
        assertEquals(1, plan.runs());
    }

    @Test
    void whatIsShortIsMadeByItsOwnPatternBeforeItIsUsed() {
        make("chest", 1, of(8, "planks"));
        make("planks", 4, of(1, "log"));
        held.put("log", 2L);
        Plan plan = planned("chest", 1);
        assertEquals(List.of(step("planks", 4, 2), step("chest", 1, 1)), plan.steps(), "the planks first, as many runs as eight take");
        assertEquals(Map.of("log", 2L), plan.take());
        assertEquals(Map.of(), plan.surplus(), "eight planks made, eight used");
        assertEquals(3, plan.runs());
    }

    @Test
    void whatIsHeldIsUsedFirstAndOnlyTheShortfallIsMade() {
        make("chest", 1, of(8, "planks"));
        make("planks", 4, of(1, "log"));
        held.put("planks", 5L);
        held.put("log", 5L);
        Plan plan = planned("chest", 1);
        assertEquals(List.of(step("planks", 4, 1), step("chest", 1, 1)), plan.steps(), "three planks short: one run");
        assertEquals(Map.of("planks", 5L, "log", 1L), plan.take(), "the five held, and the one log the run takes");
        assertEquals(Map.of("planks", 1L), plan.surplus(), "a run makes four of the three that were short");
    }

    @Test
    void aRunThatMakesMoreThanAskedLeavesTheRestAsSurplus() {
        make("stick", 4, of(2, "planks"));
        held.put("planks", 4L);
        Plan plan = planned("stick", 3);
        assertEquals(List.of(step("stick", 4, 1)), plan.steps());
        assertEquals(Map.of("planks", 2L), plan.take());
        assertEquals(Map.of("stick", 1L), plan.surplus());
        held.put("planks", 6L);
        Plan more = planned("stick", 9);
        assertEquals(List.of(step("stick", 4, 3)), more.steps(), "nine sticks take three runs of four");
        assertEquals(Map.of("planks", 6L), more.take());
        assertEquals(Map.of("stick", 3L), more.surplus());
    }

    @Test
    void whatSeveralPartsNeedOfOneItemIsAddedUpBeforeItsRunsAreCounted() {
        make("tool_set", 1, of(1, "pickaxe"), of(1, "axe"));
        make("pickaxe", 1, of(2, "stick"), of(3, "iron"));
        make("axe", 1, of(2, "stick"), of(3, "iron"));
        make("stick", 4, of(2, "plank"));
        held.put("iron", 6L);
        held.put("plank", 10L);
        Plan plan = planned("tool_set", 1);
        assertEquals(List.of("stick", "pickaxe", "axe", "tool_set"), plan.steps().stream().map(Step::item).toList(), "sticks first, the set last");
        assertEquals(1, plan.steps().get(0).runs(), "four sticks from one run, not two runs of two parts' own");
        assertEquals(Map.of("iron", 6L, "plank", 2L), plan.take());
        assertEquals(Map.of(), plan.surplus());
    }

    @Test
    void theItemAskedForIsMadeNewWhateverIsHeldOfIt() {
        make("chest", 1, of(8, "planks"));
        held.put("planks", 8L);
        held.put("chest", 100L);
        Plan plan = planned("chest", 1);
        assertEquals(List.of(step("chest", 1, 1)), plan.steps());
        assertEquals(Map.of("planks", 8L), plan.take(), "none of the chests held is taken");
    }

    @Test
    void anItemShortWithNoPatternFailsNamingItAndHowManyAreShort() {
        make("chest", 1, of(8, "planks"));
        held.put("planks", 5L);
        assertEquals(new Result.NoPattern("planks", 3), plan("chest", 1, 1_000), "five of eight held");
        held.clear();
        assertEquals(new Result.NoPattern("planks", 8), plan("chest", 1, 1_000));
        held.put("planks", -5L);
        assertEquals(new Result.NoPattern("planks", 8), plan("chest", 1, 1_000), "a negative count counts as none");
        assertEquals(new Result.NoPattern("sword", 2), plan("sword", 2, 1_000), "the item asked for has no pattern");
    }

    @Test
    void anIngredientTakesTheAlternativeWithTheMostHeld() {
        make("chest", 1, of(8, "oak", "birch"));
        held.put("oak", 3L);
        held.put("birch", 8L);
        Plan plan = planned("chest", 1);
        assertEquals(Map.of("birch", 8L), plan.take());
        assertEquals(List.of(step("chest", 1, 1)), plan.steps());
    }

    @Test
    void withNoneHeldAnIngredientTakesTheFirstAlternativeThatHasAPatternThenTheFirst() {
        make("chest", 1, of(8, "oak", "birch"));
        make("birch", 4, of(1, "birch_log"));
        held.put("birch_log", 2L);
        Plan plan = planned("chest", 1);
        assertEquals(List.of(step("birch", 4, 2), step("chest", 1, 1)), plan.steps(), "oak has no pattern, birch has");
        assertEquals(Map.of("birch_log", 2L), plan.take());
        patterns.remove("birch");
        held.clear();
        assertEquals(new Result.NoPattern("oak", 8), plan("chest", 1, 1_000), "none has one: the first, which fails");
    }

    @Test
    void aSecondInputOfTheSameItemsSeesWhatTheFirstAskedFor() {
        make("machine", 1, of(3, "a", "b"), of(3, "a", "b"));
        held.put("a", 4L);
        held.put("b", 3L);
        Plan plan = planned("machine", 1);
        assertEquals(Map.of("a", 3L, "b", 3L), plan.take(), "a's spare is one after the first input, so the second input takes b");
    }

    @Test
    void patternsThatLoopFailUnlessWhatIsHeldBreaksTheLoop() {
        make("iron_block", 1, of(9, "iron_ingot"));
        make("iron_ingot", 1, of(1, "iron_block"));
        Result loop = plan("iron_block", 1, 1_000);
        assertInstanceOf(Result.Cycle.class, loop, () -> "a loop: " + loop);
        held.put("iron_ingot", 9L);
        Plan plan = planned("iron_block", 1);
        assertEquals(List.of(step("iron_block", 1, 1)), plan.steps(), "with the nine ingots held the block needs none made");
        assertEquals(Map.of("iron_ingot", 9L), plan.take());
        held.put("iron_ingot", 4L);
        held.put("iron_block", 1L);
        assertInstanceOf(Result.Cycle.class, plan("iron_block", 1, 1_000), "five ingots short, made from a block that is made from ingots");
    }

    @Test
    void anItemThatTakesItselfIsALoop() {
        make("x", 1, of(1, "x"));
        assertInstanceOf(Result.Cycle.class, plan("x", 1, 1_000));
    }

    @Test
    void aTreeWithMoreRunsThanTheLimitIsTooBig() {
        make("a", 1, of(2, "b"));
        make("b", 1, of(2, "c"));
        make("c", 1, of(2, "d"));
        held.put("d", 100L);
        assertEquals(1 + 2 + 4, planned("a", 1).runs());
        assertEquals(new Result.TooBig(7), plan("a", 1, 6), "7 runs against a limit of 6");
        assertInstanceOf(Result.Planned.class, plan("a", 1, 7));
        assertInstanceOf(Result.TooBig.class, plan("a", 2_000_000_000L, Long.MAX_VALUE), "past the limit whatever the caller allows");
    }

    @Test
    void stepsAreOrderedWithWhatAStepTakesBeforeIt() {
        make("a", 1, of(1, "b"));
        make("b", 1, of(1, "c"));
        make("c", 1, of(1, "d"));
        held.put("d", 1L);
        assertEquals(List.of("c", "b", "a"), planned("a", 1).steps().stream().map(Step::item).toList());
    }

    @Test
    void aCountPastAnIntIsKept() {
        make("stick", 4, of(1, "plank"));
        held.put("plank", 750_000_000L);
        Result result = plan("stick", 3_000_000_000L, TreePlanner.RUNS_LIMIT);
        Plan plan = assertInstanceOf(Result.Planned.class, result, () -> "no plan: " + result).plan();
        assertEquals(750_000_000L, plan.steps().get(0).runs());
        assertEquals(3_000_000_000L, plan.steps().get(0).total());
        assertEquals(Map.of("plank", 750_000_000L), plan.take());
        assertEquals(Map.of(), plan.surplus());
    }

    @Test
    void whatARunGivesBackBesidesItsResultIsSurplus() {
        patterns.put("cake", new Pattern("recipe/cake", "cake", 1, List.of(new Made("bucket", 3)), List.of(of(3, "milk"), of(2, "sugar"))));
        held.put("milk", 6L);
        held.put("sugar", 4L);
        Plan plan = planned("cake", 2);
        assertEquals(Map.of("milk", 6L, "sugar", 4L), plan.take());
        assertEquals(Map.of("bucket", 6L), plan.surplus());
    }

    @Test
    void nothingAskedForIsRefused() {
        make("chest", 1, of(8, "planks"));
        held.put("planks", 8L);
        assertEquals(new Result.BadRequest(), plan("chest", 0, 1_000));
        assertEquals(new Result.BadRequest(), plan("chest", -3, 1_000));
        assertEquals(new Result.BadRequest(), plan("", 1, 1_000));
        assertEquals(new Result.BadRequest(), plan("chest", 1, 0));
    }

    @Test
    void aPatternOrAnInputThatCouldNeverRunIsRefusedWhenItIsMade() {
        assertThrows(IllegalArgumentException.class, () -> new Input(List.of(), 1));
        assertThrows(IllegalArgumentException.class, () -> new Input(List.of("planks"), 0));
        assertThrows(IllegalArgumentException.class, () -> new Made("bucket", 0));
        assertThrows(IllegalArgumentException.class, () -> new Pattern("recipe/x", "x", 0, List.of()));
        assertTrue(new Pattern("recipe/x", "x", 1, List.of()).inputs().isEmpty(), "a pattern that takes nothing is allowed");
    }
}
