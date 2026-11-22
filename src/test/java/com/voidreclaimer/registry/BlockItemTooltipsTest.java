package com.voidreclaimer.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/**
 * The line under a block item's name ({@link BlockItemTooltips}): when it is added, and which block items have one in the English lang
 * file, read from the generated file so this needs no game. What a stack really shows is {@code ItemTooltipGameTests}.
 */
class BlockItemTooltipsTest {
    /** The block items whose line this keeps: the machines, the legacy Mass Driver and the holo-display. */
    private static final List<String> MACHINES = List.of("backup_core", "cargo_railgun", "charging_pad", "cloud_siphon", "data_monolith", "electrolyzer",
            "fabricator", "greenhouse", "heater", "holo_projector", "kinetic_drive_base", "magnetic_barrel_nozzle", "monolith_stone", "payload_chamber",
            "portal_frame", "probe_launcher", "pylon_stone", "railgun_catcher", "relay", "shield_pylon", "spinner", "uplink_seat");
    /** NeoForge wraps a long tooltip line, and more than this runs to four lines on a small window. */
    private static final int MOST = 170;
    private static final String BLOCK = "block.void_reclaimer.fabricator";

    private static JsonObject lang() throws IOException {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return JsonParser.parseString(Files.readString(path.resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json"))).getAsJsonObject();
    }

    @Test
    void aBlockItemWithALineShowsItUnderItsBlocksKey() {
        List<String> asked = new ArrayList<>();
        Optional<Component> line = BlockItemTooltips.line(true, BLOCK, List.of(Component.literal("Fabricator")), key -> {
            asked.add(key);
            return true;
        });
        assertEquals(List.of(BLOCK + ".tooltip"), asked, "it asked the language for another key");
        assertTrue(line.isPresent(), "a line the language has was not shown");
        assertEquals(BLOCK + ".tooltip", ((TranslatableContents) line.get().getContents()).getKey());
    }

    @Test
    void aBlockItemWithNoLineShowsNothing() {
        assertFalse(BlockItemTooltips.line(true, BLOCK, List.of(), key -> false).isPresent(), "a line the language lacks was shown");
    }

    @Test
    void anItemThatIsNoBlockItemIsLeftToItsOwnClass() {
        assertFalse(BlockItemTooltips.line(false, "item.void_reclaimer.plate", List.of(), key -> true).isPresent(),
                "a plain item was given a second line: DescribedItem shows its own");
    }

    @Test
    void aLineAlreadyShownIsNotShownTwice() {
        List<Component> shown = List.of(Component.literal("Fabricator"), Component.translatable(BLOCK + ".tooltip"));
        assertFalse(BlockItemTooltips.line(true, BLOCK, shown, key -> true).isPresent(), "the block's line would be shown twice");
        List<Component> other = List.of(Component.literal("Fabricator"), Component.translatable(BLOCK + ".other"));
        assertTrue(BlockItemTooltips.line(true, BLOCK, other, key -> true).isPresent(), "another line hid the block's own");
    }

    @Test
    void everyMachineHasANameAndALineThatFits() throws IOException {
        JsonObject lang = lang();
        List<String> wrong = new ArrayList<>();
        for (String id : MACHINES) {
            String name = "block.void_reclaimer." + id;
            if (!lang.has(name)) {
                wrong.add(id + " is not a block of ours: no " + name);
                continue;
            }
            String key = name + ".tooltip";
            if (!lang.has(key) || lang.get(key).getAsString().isBlank()) {
                wrong.add(id + " has no line " + key);
            } else if (lang.get(key).getAsString().length() > MOST) {
                wrong.add(id + " has a line of " + lang.get(key).getAsString().length() + " characters, over " + MOST);
            } else if (lang.get(key).getAsString().contains("%")) {
                wrong.add(id + " has a line with a format mark, and a tooltip has no arguments to fill it");
            }
        }
        assertTrue(wrong.isEmpty(), "the machines' lines: " + wrong);
    }

    @Test
    void noLineIsKeptForABlockThatIsNotOurs() throws IOException {
        JsonObject lang = lang();
        List<String> lonely = new ArrayList<>();
        for (String key : lang.keySet()) {
            if (key.startsWith("block.void_reclaimer.") && key.endsWith(".tooltip") && !lang.has(key.substring(0, key.length() - ".tooltip".length()))) {
                lonely.add(key);
            }
        }
        assertTrue(lonely.isEmpty(), "lines for blocks with no name: " + lonely);
    }

    @Test
    void everyBlockLineIsOneTheMachinesListKeeps() throws IOException {
        List<String> unlisted = new ArrayList<>();
        for (String key : lang().keySet()) {
            if (key.startsWith("block.void_reclaimer.") && key.endsWith(".tooltip")) {
                String id = key.substring("block.void_reclaimer.".length(), key.length() - ".tooltip".length());
                if (!MACHINES.contains(id)) {
                    unlisted.add(id);
                }
            }
        }
        assertTrue(unlisted.isEmpty(), "a line with no place in this test's list (add it, so its length is kept): " + unlisted);
    }
}
