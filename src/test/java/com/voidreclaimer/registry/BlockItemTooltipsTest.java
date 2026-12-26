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
    /** The block items whose line this keeps: the machines, the legacy Mass Driver, the holo-display, the thrusters, hatches, sensors, the hull blocks and the machines placed by hand. */
    private static final List<String> BLOCKS = List.of("air_vent", "airlock_panel", "airship_envelope", "alarm_light", "alarm_panel", "airship_propeller", "antenna_dish", "antenna_mast", "artificial_mass", "asteroid_tug", "backup_core", "bio_engine", "blast_door", "blueprint_printer", "brass_trim_strip", "bunk",
            "cable_reel", "cable_tray", "cargo_crate", "cargo_net", "cargo_railgun", "charging_pad", "chemical_thruster", "cloud_siphon", "container_latch", "copper_trim_strip", "marking", "crew_locker", "crew_station", "data_monolith", "deck_grating", "deck_railing", "dock_strut", "docking_clamp", "dust_tank",
            "electrolyzer", "engine_bell", "engine_housing", "fabricator", "floating_clutter", "hangar_door", "galley_counter", "gondola_hull", "gravity_generator", "grab_rail", "greenhouse", "powered_press", "hangar_cradle", "hazard_plating", "heater", "helm", "holo_projector",
            "hull_battery", "hull_camera", "hull_door", "hull_frame", "hull_hatch", "hull_lamp", "hull_link", "hull_pipe", "hull_plating", "hull_rungs", "hull_truss", "intake", "ion_thruster", "iris_hatch",
            "jump_drive", "kinetic_drive_base", "landing_leg", "launch_controller", "mag_clamp", "magnetic_barrel_nozzle", "matter_extractor", "medicine_cabinet", "monolith_stone", "nav_light", "parts_shelf", "payload_chamber",
            "plant_tray", "porthole", "portal_frame", "poster", "pressure_door", "probe_launcher", "pylon_stone", "quantum_receiver", "radiator_panel", "railgun_catcher", "rcs_thruster", "recycler", "reaction_wheel_gyroscope",
            "registry_plate", "relay", "repair_bay", "repair_bay_frame", "scaffold", "shield_pylon", "sky_sensor", "sliding_hatch", "solar_panel", "solar_tracker", "solar_tracker_mk2", "spinner",
            "station_anchor", "station_core", "rich_asteroid_carbon", "rich_asteroid_ice", "rich_asteroid_metallic", "rich_asteroid_silicate", "steam_turbine", "stool", "storage_label", "storage_link_cable", "strapped_fuel_tank", "suit_rack", "survey_scanner", "swarm_dish", "table", "terraforming_spire", "tether_anchor", "tool_rack",
            "docking_collar", "folded_solar_wing", "tool_hooks", "tube_bend", "tube_crossing", "tube_end_cap", "tube_section", "tube_window", "wide_tube_bend", "wide_tube_crossing",
            "wide_tube_end_cap", "wide_tube_section", "wide_tube_window", "uplink_seat", "vessel_sensor", "video_screen", "viewport", "wall_screen", "wall_shelf", "wired_conduit", "wired_hull_plate");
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
        for (String id : BLOCKS) {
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
                if (!BLOCKS.contains(id)) {
                    unlisted.add(id);
                }
            }
        }
        assertTrue(unlisted.isEmpty(), "a line with no place in this test's list (add it, so its length is kept): " + unlisted);
    }
}
