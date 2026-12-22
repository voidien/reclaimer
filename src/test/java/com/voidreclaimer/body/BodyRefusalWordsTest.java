package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/**
 * A refused part says what to do next (first-hour pass, 2026-11-21: a tier 2 part offered on a Core Mk I said only "The core can't run
 * a part of that tier", with nothing of the stronger core it waited for).
 */
class BodyRefusalWordsTest {
    private static final Path LANG = root().resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json");

    /** The repository's root, whatever folder the test task runs in. */
    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void aPartAboveTheCoresTierSaysToFitAStrongerCoreFirst() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        String line = lang.get("message.void_reclaimer.body.tier_too_high").getAsString();
        assertTrue(line.contains("stronger core module"), "the tier refusal names the way on: " + line);
    }

    /**
     * A section swap sends back the modules the new one has no mount for, and says which (the replay of 2026-11-24, when a core section still
     * made a Drone a Mech: it read "Accel 0.000" with no word of what had come off; the owner's answer names them): no line for none, a line with a place for
     * each name up to three, and for more three names and the count of the rest.
     */
    @Test
    void aSwapThatSendsModulesBackNamesThem() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        assertNull(BodyRules.modulesReturnedKey(0), "nothing came off, nothing is said");
        for (int modules = 1; modules <= 6; modules++) {
            String line = lang.get(BodyRules.modulesReturnedKey(modules)).getAsString();
            int places = line.split("%s", -1).length - 1;
            int named = Math.min(modules, BodyRules.MODULES_NAMED);
            assertEquals(named + (modules > named ? 1 : 0), places, modules + " modules: " + line);
            assertTrue(line.contains("returned: fit " + (modules == 1 ? "it once its section is" : "them once their sections are") + " in"),
                    "the line says what to do with them: " + line);
        }
    }

    /** A swap line names a module once, with how many there are: a full Drone's shell read "Thruster Mk I, Thruster Mk I and 4 more". */
    @Test
    void aSwapLineNamesEachModuleOnceWithItsCount() throws IOException {
        List<Component> grouped = BodyRules.namesGrouped(List.of(Component.literal("Dust Sensor"), Component.literal("Thruster Mk I"),
                Component.literal("Thruster Mk I"), Component.literal("Tool Claw"), Component.literal("Thruster Mk I")));
        assertEquals(3, grouped.size(), "three kinds, three names");
        assertEquals("Dust Sensor", grouped.get(0).getString());
        assertEquals("Tool Claw", grouped.get(2).getString());
        TranslatableContents count = (TranslatableContents) grouped.get(1).getContents();
        assertEquals("message.void_reclaimer.body.named_count", count.getKey());
        assertEquals(3, count.getArgs()[0], "the count of the repeated one");
        assertEquals("Thruster Mk I", ((Component) count.getArgs()[1]).getString());
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        assertEquals("%s %s", lang.get(count.getKey()).getAsString(), "the count before the name");
        List<Component> six = List.of(Component.literal("A"), Component.literal("B"), Component.literal("C"), Component.literal("D"),
                Component.literal("E"), Component.literal("F"));
        Object[] args = BodyRules.namedLineArgs(six);
        assertEquals(4, args.length, "three names and a count");
        assertEquals(3, args[3], "the rest counted");
        assertEquals(2, BodyRules.namedLineArgs(six.subList(0, 2)).length, "two names, no count");
        assertEquals(3, BodyRules.namedLineArgs(six.subList(0, 3)).length, "three names, no count");
    }

    /** Another frame's core section is refused, and the line names the way to that body: its Remote Shell, set down and climbed into. */
    @Test
    void anotherBodysFrameSaysToBuildItsShellAndClimbIn() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        String line = lang.get(BodyRules.messageKey(BodyRules.Check.OTHER_FRAME)).getAsString();
        assertTrue(line.contains("Remote Shell") && line.contains("set it down") && line.contains("climb in"), "the refusal names every step: " + line);
        String design = lang.get("message.void_reclaimer.blueprint.other_frame").getAsString();
        assertTrue(design.contains("%1$s") && design.contains("Climb into"), "a design of another frame says what it is and the way on: " + design);
        String codex = lang.get("codex.void_reclaimer.body.text").getAsString();
        assertTrue(codex.contains("stays the frame it was built on") && codex.contains("Remote Shell"), "the Codex says the same: " + codex);
        for (String size : List.of("drone", "diver", "mech", "colossus")) {
            String shell = lang.get("replicator.void_reclaimer.description." + size + "_shell_parts").getAsString();
            assertTrue(shell.contains("climb in"), "the shell's design says it can be worn: " + shell);
        }
    }

    /** No line tells the player to fit a core section to become another body: that was the way before the shells were (2026-12-22). */
    @Test
    void noLineSaysACoreSectionMakesAnotherBody() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (String key : lang.keySet()) {
            String line = lang.get(key).getAsString();
            for (String old : List.of("makes the body a", "to become a Diver", "to become a Mech", "to become a Colossus", "Swap it for the", "Swap its torso", "takes over the parts", "old Drone stays")) {
                assertTrue(!line.contains(old), key + " still tells of the swap: " + line);
            }
        }
        for (String part : List.of("drone_hull", "diver_suit", "mech_torso", "colossus_torso")) {
            String tip = lang.get("item.void_reclaimer." + part + ".tooltip").getAsString();
            assertTrue(tip.contains("Fits only a "), part + " says which body it fits: " + tip);
        }
        for (String kit : List.of("mech", "colossus")) {
            String text = lang.get("replicator.void_reclaimer.description." + kit + "_core_kit").getAsString();
            assertTrue(text.startsWith("Spares for a ") && text.contains("make its Remote Shell"), "the kit says it is spares, and how the body is got: " + text);
        }
    }
}
