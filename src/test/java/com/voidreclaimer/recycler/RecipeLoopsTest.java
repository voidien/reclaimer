package com.voidreclaimer.recycler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.recycler.RecipeLoops.Dust;
import com.voidreclaimer.recycler.RecipeLoops.Finding;
import com.voidreclaimer.recycler.RecipeLoops.Input;
import com.voidreclaimer.recycler.RecipeLoops.Option;
import com.voidreclaimer.recycler.RecipeLoops.Output;
import com.voidreclaimer.recycler.RecipeLoops.Way;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The search for recipes that pay in the Recycler ({@link RecipeLoops}), with names standing in for items. */
class RecipeLoopsTest {
    private static Dust metal(double amount) {
        return new Dust(Map.of(DustKinds.METALLIC, amount));
    }

    private static Input<String> in(double count, String... anyOf) {
        return new Input<>(Arrays.stream(anyOf).map(item -> new Option<>(item, (String) null)).toList(), count);
    }

    private static Output<String> out(String item, double count, double recycled) {
        return new Output<>(item, count, metal(recycled));
    }

    /** What one of a thing gives recycled: as {@link #out} says of it in {@code ways}, or nothing. */
    private static RecipeLoops.Result<String> judge(List<Way<String>> ways) {
        return RecipeLoops.judge(ways, item -> ways.stream().flatMap(way -> way.outputs().stream()).filter(output -> output.item().equals(item))
                .map(Output::recycled).findFirst().orElse(Dust.NONE));
    }

    private static List<String> ids(List<Finding<String>> findings) {
        return findings.stream().map(finding -> finding.way().id()).toList();
    }

    /** A log for 4 dust, four planks a log by hand: a plank is worth 1, and three quarters of that come back. */
    private static final Way<String> LOG = new Way<>("log", metal(4), List.of(), List.of(out("log", 1, 3)));
    private static final Way<String> BY_HAND = new Way<>("by hand", Dust.NONE, List.of(in(1, "log")), List.of(out("plank", 4, 0.75)));

    @Test
    void aRouteUnderTheRecyclersShareOfTheUsualOnePays() {
        assertTrue(judge(List.of(LOG, BY_HAND)).loops().isEmpty(), "making and recycling at three quarters never pays");
        // A saw that gets six planks: 4 dust in, 4.5 back.
        var result = judge(List.of(LOG, BY_HAND, new Way<>("saw", Dust.NONE, List.of(in(1, "log")), List.of(out("plank", 6, 0.75)))));
        assertEquals(List.of("saw"), ids(result.loops()));
        assertEquals(0.5, result.loops().get(0).gain(), 1e-9);
    }

    @Test
    void aLoopIsFoundThroughAChainOfWaysAndByItsCheapestInput() {
        // The saw's cheap plank goes on into a stool worth four of the usual ones, listed first so its price has to wait.
        var stool = new Way<>("stool", Dust.NONE, List.of(in(4, "plank", "gold")), List.of(out("stool", 1, 3)));
        var saw = new Way<>("saw", Dust.NONE, List.of(in(1, "log")), List.of(out("plank", 8, 0)));
        var gold = new Way<>("gold", metal(9), List.<Input<String>>of(), List.of(out("gold", 1, 0)));
        assertEquals(List.of("stool"), ids(judge(List.of(stool, gold, saw, LOG)).loops()));
    }

    @Test
    void whatComesOutBesideCountsAndSoDoesAChance() {
        var crush = new Way<>("crush", Dust.NONE, List.of(in(1, "log")), List.of(out("chip", 1, 3), out("bark", 0.5, 3)));
        assertEquals(List.of("crush"), ids(judge(List.of(LOG, crush)).loops()));
        assertTrue(judge(List.of(LOG, new Way<>("crush", Dust.NONE, List.of(in(1, "log")), List.of(out("chip", 1, 3), out("bark", 0.3, 3))))).loops().isEmpty());
    }

    @Test
    void dustOutOfSomethingNoDustPaysForIsFreeAndNamed() {
        var hull = new Way<>("hull", metal(1), List.of(in(1, "ingot"), in(1, "log")), List.of(out("hull", 1, 9)));
        // Painting one adds nothing: the dye is free, but the hull gave as much before.
        var paint = new Way<>("paint", Dust.NONE, List.of(in(1, "hull"), in(1, "dye")), List.of(out("red hull", 1, 9)));
        var result = judge(List.of(LOG, hull, paint));
        assertTrue(result.loops().isEmpty());
        assertEquals(List.of("hull"), ids(result.free()));
        assertEquals(Set.of("ingot"), result.free().get(0).free());
        // 9 back for 1 of its own and the 3 the log gives as it is.
        assertEquals(5, result.free().get(0).gain(), 1e-9);
        assertEquals(Set.of("ingot"), RecipeLoops.byFree(result.free(), name -> name).keySet());
    }

    @Test
    void aWayThatPaysOnlyOnInputsFoundIsNoLoop() {
        // A log costs 4 and gives 3: at 3.5 the stool pays on a log found, not on one made.
        var result = judge(List.of(LOG, new Way<>("stool", Dust.NONE, List.of(in(1, "log")), List.of(out("stool", 1, 3.5)))));
        assertTrue(result.loops().isEmpty() && result.free().isEmpty());
        assertEquals(List.of("stool"), ids(result.better()));
    }

    @Test
    void aThingHandedBackCostsNothingAndAnotherComesOffThePrice() {
        var tool = new Way<>("tool", metal(8), List.of(), List.of(out("tool", 1, 6)));
        var full = new Way<>("full", metal(3), List.of(in(1, "tool")), List.of(out("full", 1, 0)));
        var kept = new Way<>("kept", metal(1), List.of(new Input<>(List.of(new Option<>("tool", "tool")), 1)), List.of(out("a", 1, 2)));
        var emptied = new Way<>("emptied", Dust.NONE, List.of(new Input<>(List.of(new Option<>("full", "tool")), 1)), List.of(out("b", 1, 2)));
        var result = judge(List.of(tool, full, kept, emptied));
        assertEquals(List.of("kept"), ids(result.loops()));
        // 11 for the full one, 8 handed back: 3 in and 2 out, so it does not pay.
        assertEquals(3, result.fromDust().get("b").total(), 1e-9);
    }

    @Test
    void oneKindTurnedIntoAnotherIsListedThoughItPaysNothing() {
        var ice = new Dust(Map.of(DustKinds.ICE, 3.0));
        var turn = new Way<>("turn", metal(4), List.<Input<String>>of(), List.of(new Output<>("cube", 1, ice)));
        var result = judge(List.of(turn, LOG));
        assertTrue(result.loops().isEmpty());
        assertEquals(List.of("turn"), ids(result.turns()));
        assertEquals(Set.of(DustKinds.ICE), result.turns().get(0).grows());
    }
}
