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
 * A refused part says what to do next (first-hour pass, 2026-11-21: a Mech Torso offered on a Drone's Core Mk I said only "The core can't run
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
     * A new frame's swap sends the old sections' modules back, and says which (the replay of 2026-11-24: a Drone made a Mech read "Accel 0.000"
     * with no word that its thruster, sensor and tool had come off; the owner's answer names them): no line for none, a line with a place for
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
        assertTrue(lang.get("codex.void_reclaimer.body.text").getAsString().contains("come off with their modules"), "the Codex says the same");
    }

    /**
     * The Mech step leaves the old Drone as a Remote Shell with its modules on it, and says so (the playthrough of 2026-12-20: the swap is
     * made in the Replicator, whose screen hid the shell, and the Drone's sensor and tools seemed lost). With none on it the line only says
     * the shell is there; with some it names them as the returned line does, and says the way back: scrap the shell, then use its wreck.
     */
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

    @Test
    void theMechStepSaysTheOldDroneKeepsItsModulesAndHowToGetThem() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        String bare = lang.get(BodyRules.droneShellLeftKey(0)).getAsString();
        assertEquals("My old Drone stays here as a Remote Shell.", bare, "a shell with no modules has nothing to take back");
        for (int modules = 1; modules <= 6; modules++) {
            String key = BodyRules.droneShellLeftKey(modules);
            assertTrue(lang.has(key), modules + " modules: no line " + key);
            String line = lang.get(key).getAsString();
            int places = line.split("%s", -1).length - 1;
            int named = Math.min(modules, BodyRules.MODULES_NAMED);
            assertEquals(named + (modules > named ? 1 : 0), places, modules + " modules: " + line);
            assertTrue(line.startsWith("My old Drone stays here as a Remote Shell, with its "), "the line says where the modules are: " + line);
            assertTrue(line.endsWith("Sneak and use it to scrap it, then use the wreck to take " + (modules == 1 ? "it." : "them.")),
                    "the line says how to get them back: " + line);
        }
        assertEquals(BodyRules.droneShellLeftKey(4), BodyRules.droneShellLeftKey(9), "past three, one line counts the rest");
        assertTrue(lang.get("message.void_reclaimer.shell.scrapped").getAsString().contains("stay in the wreck"),
                "scrapping keeps the modules in the wreck, as the line says");
    }
}
