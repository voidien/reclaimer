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
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/**
 * The line a plain item shows under its name ({@link DescribedItem}): its key, its style, and that the items a player holds in the
 * first hours (the wreck loot, the components, the raw items of the Replicator) and the modules that show no stats line of their own
 * each have one in the English lang file, read from the generated file so this needs no game. What the stack really shows is
 * {@code ItemTooltipGameTests}.
 */
class DescribedItemTextTest {
    /**
     * The items whose line this keeps: what a player holds in the first hours, then the tool, sensor, link and utility modules that show no stats
     * line saying what they do (the Seed Vault too), the Cortex, and the plain items of the late game (the Ion Shield Upgrade, the Filter Cartridge, the probe
     * parts, the Shield Cell) and the Portal Igniter, then the Running Lights and the six Remote Shells.
     */
    private static final List<String> DESCRIBED = List.of("relic_scrap", "plate", "motor", "circuit", "power_cell", "superconductor", "void_alloy",
            "carbon_flakes", "metallic_grains", "raw_ice_shards", "silicon_grit",
            "matter_harvester", "mechanical_drill", "cutting_torch", "mining_laser", "tractor_beam", "repair_arm", "wreck_finder", "ore_prospector", "relic_scanner",
            "storm_scanner", "gravimeter", "swarm_uplink", "minds_eye", "signal_mapper", "range_module", "uplink_module", "seed_vault", "cortex",
            "ion_shield_upgrade", "filter_cartridge", "probe_casing", "survey_probe", "launcher_coil", "shield_cell", "portal_igniter",
            "running_lights", "drone_shell", "mech_shell", "ship_shell", "shuttle_shell", "titan_shell", "colossus_shell");
    /** NeoForge wraps a long tooltip line, and more than this runs to four lines on a small window. */
    private static final int MOST = 170;

    private static JsonObject lang() throws IOException {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return JsonParser.parseString(Files.readString(path.resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json"))).getAsJsonObject();
    }

    @Test
    void theKeyIsTheItemsNameAndTooltip() {
        assertEquals("item.void_reclaimer.plate.tooltip", DescribedItem.key("item.void_reclaimer.plate"));
    }

    @Test
    void anItemWithALineShowsItGrayUnderThatKey() {
        List<String> asked = new ArrayList<>();
        Optional<Component> line = DescribedItem.line("item.void_reclaimer.plate", key -> {
            asked.add(key);
            return true;
        });
        assertEquals(List.of("item.void_reclaimer.plate.tooltip"), asked, "it asked the language for another key");
        assertTrue(line.isPresent(), "a line the language has was not shown");
        assertEquals("item.void_reclaimer.plate.tooltip", ((TranslatableContents) line.get().getContents()).getKey());
        assertEquals(ChatFormatting.GRAY.getColor(), line.get().getStyle().getColor().getValue(), "the line is not gray");
    }

    @Test
    void anItemWithNoLineShowsNothing() {
        assertFalse(DescribedItem.line("item.void_reclaimer.plate", key -> false).isPresent(), "a line the language lacks was shown");
    }

    @Test
    void everyDescribedItemHasANameAndALineThatFits() throws IOException {
        JsonObject lang = lang();
        List<String> wrong = new ArrayList<>();
        for (String id : DESCRIBED) {
            String name = "item.void_reclaimer." + id;
            if (!lang.has(name)) {
                wrong.add(id + " is not an item of ours: no " + name);
                continue;
            }
            String key = DescribedItem.key(name);
            if (!lang.has(key) || lang.get(key).getAsString().isBlank()) {
                wrong.add(id + " has no line " + key);
            } else if (lang.get(key).getAsString().length() > MOST) {
                wrong.add(id + " has a line of " + lang.get(key).getAsString().length() + " characters, over " + MOST);
            }
        }
        assertTrue(wrong.isEmpty(), "the described items' lines: " + wrong);
    }

    /**
     * Nothing in deep space pulls a dropped item to the player: the Matter Harvester's blocks and the Mining Laser's ore hang where the
     * rock was (the Omen's survival run, 2026-11-22). So what says "drop" says how to get it, by the Tractor Beam's own name, and the
     * Harvester's lines say the drops hang, since a player who has no Tractor Beam yet can still fly through them.
     */
    @Test
    void aToolThatLeavesADropSaysHowToGetIt() throws IOException {
        JsonObject lang = lang();
        String beam = lang.get("item.void_reclaimer.tractor_beam").getAsString();
        List<String> wrong = new ArrayList<>();
        for (String key : List.of("item.void_reclaimer.matter_harvester.tooltip", "replicator.void_reclaimer.description.matter_harvester",
                "item.void_reclaimer.mining_laser.tooltip")) {
            String line = lang.get(key).getAsString();
            if (!line.contains(beam)) {
                wrong.add(key + " does not name the " + beam + ": " + line);
            }
        }
        for (String key : List.of("item.void_reclaimer.matter_harvester.tooltip", "replicator.void_reclaimer.description.matter_harvester")) {
            if (!lang.get(key).getAsString().contains("hang where the rock was")) {
                wrong.add(key + " does not say the drops hang where the rock was");
            }
        }
        assertTrue(wrong.isEmpty(), "a drop's lines: " + wrong);
    }
}
