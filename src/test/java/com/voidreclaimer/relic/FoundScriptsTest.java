package com.voidreclaimer.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Where a found script lives says what it is (CC track, item 11): the kind, the log it comes with, and its name. */
class FoundScriptsTest {
    private static ResourceLocation at(String ns, String path) {
        return ResourceLocation.fromNamespaceAndPath(ns, path);
    }

    private static Optional<FoundScripts.Script> parse(String path) {
        return FoundScripts.parse(at("some_pack", path));
    }

    @Test
    void thePlaceNamesTheKindTheLogAndTheProgram() {
        FoundScripts.Script script = parse("found_scripts/void_reclaimer/ship/4/shelter.lua").orElseThrow();
        assertEquals(at("void_reclaimer", "ship"), script.kind());
        assertEquals(4, script.order());
        assertEquals("shelter", script.name());
        assertEquals("shelter.lua", script.fileName());
    }

    @Test
    void aKindsPathMayHoldSlashes() {
        FoundScripts.Script script = parse("found_scripts/my_pack/wrecks/deep/12/dock-keeper.lua").orElseThrow();
        assertEquals(at("my_pack", "wrecks/deep"), script.kind());
        assertEquals(12, script.order());
        assertEquals("dock-keeper", script.name());
    }

    @Test
    void aPlaceThatIsNotAScriptIsRefused() {
        assertTrue(parse("found_scripts/void_reclaimer/ship/shelter.lua").isEmpty(), "no log order");
        assertTrue(parse("found_scripts/ship/4/shelter.lua").isEmpty(), "no kind namespace");
        assertTrue(parse("found_scripts/void_reclaimer/ship/four/shelter.lua").isEmpty(), "the order is no number");
        assertTrue(parse("found_scripts/void_reclaimer/ship/0/shelter.lua").isEmpty(), "logs count from 1");
        assertTrue(parse("found_scripts/void_reclaimer/ship/-1/shelter.lua").isEmpty(), "a negative order");
        assertTrue(parse("found_scripts/void_reclaimer/ship/04/shelter.lua").isEmpty(), "an order with a leading zero is a second spelling of 4");
        assertTrue(parse("found_scripts/void_reclaimer/ship/4/shelter.txt").isEmpty(), "CC runs .lua");
        assertTrue(parse("found_scripts/void_reclaimer/ship/4/.lua").isEmpty(), "no name");
        assertTrue(parse("other_folder/void_reclaimer/ship/4/shelter.lua").isEmpty(), "outside the folder");
    }

    private static FoundScripts.Script script(String kind, int order, String name) {
        return new FoundScripts.Script(at("void_reclaimer", kind), order, name, at("void_reclaimer", "found_scripts/" + kind + "/" + order + "/" + name + ".lua"));
    }

    @Test
    void scriptsComeByKindThenLogThenName() {
        List<FoundScripts.Script> sorted = FoundScripts.sorted(List.of(script("ship", 5, "b"), script("mind", 1, "z"), script("ship", 2, "z"), script("ship", 5, "a")));
        assertEquals(List.of("mind/1/z", "ship/2/z", "ship/5/a", "ship/5/b"),
                sorted.stream().map(s -> s.kind().getPath() + "/" + s.order() + "/" + s.name()).toList());
    }

    @Test
    void twoProgramsOfOneNameOnOneKindKeepTheEarlierLog() {
        List<FoundScripts.Script> sorted = FoundScripts.sorted(List.of(script("ship", 6, "shelter"), script("ship", 3, "shelter"), script("mind", 6, "shelter")));
        assertEquals(List.of("mind/6", "ship/3"), sorted.stream().map(s -> s.kind().getPath() + "/" + s.order()).toList());
    }

    @Test
    void aKindsScriptsAreOnlyItsOwn() {
        List<FoundScripts.Script> all = FoundScripts.sorted(List.of(script("ship", 4, "shelter"), script("mind", 1, "keeper")));
        assertEquals(List.of("shelter"), FoundScripts.of(all, at("void_reclaimer", "ship")).stream().map(FoundScripts.Script::name).toList());
        assertTrue(FoundScripts.of(all, at("void_reclaimer", "village")).isEmpty());
    }
}
