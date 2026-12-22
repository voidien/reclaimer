package com.voidreclaimer.gametest.ui;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModMaterials;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What an item says it is for, in the tooltip of its stack (`DescribedItem`): the three ways an item gets its
 * {@code item.void_reclaimer.<name>.tooltip} line, each read through the stack as a player's hover reads it, so a class that
 * stopped showing the line, or an item registered as a plain one again, fails here. Which ids have a line is
 * `DescribedItemTextTest`'s.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ItemTooltipGameTests {
    private ItemTooltipGameTests() {}

    private static List<Component> tooltip(Item item) {
        return new ItemStack(item).getTooltipLines(Item.TooltipContext.EMPTY, null, TooltipFlag.NORMAL);
    }

    /** The line of {@code key} among {@code lines}, as the player reads it, or null. */
    private static String lineOf(List<Component> lines, String key) {
        for (Component line : lines) {
            if (line.getContents() instanceof TranslatableContents translatable && translatable.getKey().equals(key)) {
                return line.getString();
            }
        }
        return null;
    }

    private static void shows(GameTestHelper helper, Item item, String id) {
        String key = "item.void_reclaimer." + id + ".tooltip";
        String text = lineOf(tooltip(item), key);
        helper.assertTrue(text != null, id + " shows no line " + key + ": " + tooltip(item));
        helper.assertTrue(!text.equals(key) && !text.isBlank(), id + " shows the key itself, not words: " + text);
    }

    /** A material, the Scrap, a module and a section each show their line. */
    @GameTest(template = "empty")
    public static void aMaterialTheScrapAModuleAndASectionShowWhatTheyAreFor(GameTestHelper helper) {
        shows(helper, ModMaterials.PLATE.get(), "plate");
        shows(helper, ModMaterials.CARBON_FLAKES.get(), "carbon_flakes");
        shows(helper, ModItems.RELIC_SCRAP.get(), "relic_scrap");
        shows(helper, ModItems.DUST_SENSOR.get(), "dust_sensor");
        shows(helper, ModItems.DRONE_HULL.get(), "drone_hull");
        helper.succeed();
    }

    /** A tool module, a sensor module, a link module and the Cortex (a plain item) each show their line. */
    @GameTest(template = "empty")
    public static void aToolASensorALinkModuleAndTheCortexShowWhatTheyDo(GameTestHelper helper) {
        shows(helper, ModItems.TRACTOR_BEAM.get(), "tractor_beam");
        shows(helper, ModItems.ORE_PROSPECTOR.get(), "ore_prospector");
        shows(helper, ModItems.UPLINK_MODULE.get(), "uplink_module");
        shows(helper, ModItems.SEED_VAULT.get(), "seed_vault");
        shows(helper, ModItems.CORTEX.get(), "cortex");
        helper.succeed();
    }

    /** A Crew pack says how far its links carry, read from the pack itself, so a recipe's or an addon's says its own. */
    @GameTest(template = "empty")
    public static void aCrewPackSaysHowFarItsLinksCarry(GameTestHelper helper) {
        ItemStack stack = new ItemStack(ModItems.CREW_PACK.get());
        String key = "tooltip.void_reclaimer.uplink.range";
        String text = lineOf(stack.getTooltipLines(Item.TooltipContext.EMPTY, null, TooltipFlag.NORMAL), key);
        helper.assertTrue(text != null && text.contains(" 64 blocks"), "the pack says " + text);
        stack.set(com.voidreclaimer.registry.ModDataComponents.UPLINK.get(), new com.voidreclaimer.api.body.UplinkStats(24.0));
        text = lineOf(stack.getTooltipLines(Item.TooltipContext.EMPTY, null, TooltipFlag.NORMAL), key);
        helper.assertTrue(text != null && text.contains(" 24 blocks"), "one of 24 blocks says " + text);
        helper.succeed();
    }

    /** A plain item the registry makes (the Shield Cell, the Launcher Coil) and the Portal Igniter, a class of its own, show their line. */
    @GameTest(template = "empty")
    public static void aPlainItemAndThePortalIgniterShowWhatTheyAreFor(GameTestHelper helper) {
        shows(helper, ModItems.SHIELD_CELL.get(), "shield_cell");
        shows(helper, ModItems.LAUNCHER_COIL.get(), "launcher_coil");
        shows(helper, ModItems.ION_SHIELD_UPGRADE.get(), "ion_shield_upgrade");
        shows(helper, ModItems.PORTAL_IGNITER.get(), "portal_igniter");
        helper.succeed();
    }

    /**
     * The Running Lights say what using them in the hand does, above the pattern they are set to; the Remote Shells (a link item that
     * took no line before) each show theirs.
     */
    @GameTest(template = "empty")
    public static void theRunningLightsAndTheRemoteShellsShowWhatTheyAreFor(GameTestHelper helper) {
        shows(helper, ModItems.RUNNING_LIGHTS.get(), "running_lights");
        List<Component> lights = tooltip(ModItems.RUNNING_LIGHTS.get());
        int said = -1;
        int pattern = -1;
        for (int i = 0; i < lights.size(); i++) {
            if (lights.get(i).getContents() instanceof TranslatableContents translatable) {
                if (translatable.getKey().equals("item.void_reclaimer.running_lights.tooltip")) {
                    said = i;
                } else if (translatable.getKey().equals("tooltip.void_reclaimer.module.light_pattern")) {
                    pattern = i;
                }
            }
        }
        helper.assertTrue(said >= 0 && pattern > said, "the Running Lights' line is not above their pattern: " + lights);
        shows(helper, ModItems.DRONE_SHELL.get(), "drone_shell");
        shows(helper, ModItems.DIVER_SHELL.get(), "diver_shell");
        shows(helper, ModItems.MECH_SHELL.get(), "mech_shell");
        shows(helper, ModItems.COLOSSUS_SHELL.get(), "colossus_shell");
        helper.succeed();
    }

    /**
     * Every block item of ours whose block has a {@code block.void_reclaimer.<name>.tooltip} line in the language shows it once, directly
     * under its name (a block item takes no line from {@code DescribedItem}: `BlockItemTooltips` adds it). The machines named here must
     * be among them, and there must be as many as the language holds, so a handler that stopped running, or an item that left the
     * registry, fails and not just a shorter list.
     */
    @GameTest(template = "empty")
    public static void aBlockItemWithALineShowsItOnceUnderItsName(GameTestHelper helper) {
        net.minecraft.locale.Language language = net.minecraft.locale.Language.getInstance();
        List<String> wrong = new java.util.ArrayList<>();
        int shown = 0;
        for (Item item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            if (!(item instanceof net.minecraft.world.item.BlockItem) || !VoidReclaimer.MOD_ID.equals(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getNamespace())) {
                continue;
            }
            String key = item.getDescriptionId() + ".tooltip";
            if (!language.has(key)) {
                continue;
            }
            List<Component> lines = tooltip(item);
            int count = 0;
            for (Component line : lines) {
                if (line.getContents() instanceof TranslatableContents translatable && translatable.getKey().equals(key)) {
                    count++;
                }
            }
            if (count != 1) {
                wrong.add(key + " is shown " + count + " times: " + lines);
            } else if (!(lines.get(1).getContents() instanceof TranslatableContents second && second.getKey().equals(key))) {
                wrong.add(key + " is not directly under the name: " + lines);
            } else {
                shown++;
            }
        }
        helper.assertTrue(wrong.isEmpty(), "block items whose line is wrong: " + wrong);
        for (String id : List.of("fabricator", "cloud_siphon", "backup_core", "kinetic_drive_base", "holo_projector", "rcs_thruster", "reaction_wheel_gyroscope", "solar_panel", "jump_drive")) {
            String key = "block.void_reclaimer." + id + ".tooltip";
            Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(VoidReclaimer.id(id));
            helper.assertTrue(item instanceof net.minecraft.world.item.BlockItem && lineOf(tooltip(item), key) != null, id + " shows no line " + key + ": " + tooltip(item));
        }
        helper.assertTrue(shown >= 68, "only " + shown + " block items show a line, and the language holds at least 68");
        helper.succeed();
    }

    /** Rich rock says what to do with it, naming the Drill (n1124d-rich-rock-whole): all four kinds, under the name. */
    @GameTest(template = "empty")
    public static void richRockSaysToGrindItWithADrill(GameTestHelper helper) {
        for (String kind : List.of("silicate", "ice", "carbon", "metallic")) {
            Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(VoidReclaimer.id("rich_asteroid_" + kind));
            String key = "block.void_reclaimer.rich_asteroid_" + kind + ".tooltip";
            helper.assertTrue(item instanceof net.minecraft.world.item.BlockItem, "rich_asteroid_" + kind + " is not a block item: " + item);
            String text = lineOf(tooltip(item), key);
            helper.assertTrue(text != null && text.contains("Mechanical Drill") && text.contains("Matter Harvester"),
                    "rich rock (" + kind + ") should name the Drill and the Harvester under its name: " + text);
        }
        helper.succeed();
    }

    /** A block item with no line of its own (a rock of an asteroid, which has no Replicator description) shows only its name, and a plain item's own line is not shown twice. */
    @GameTest(template = "empty")
    public static void aBlockItemWithNoLineShowsOnlyItsNameAndAPlainItemsLineIsNotDoubled(GameTestHelper helper) {
        Item granite = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(VoidReclaimer.id("asteroid_granite"));
        helper.assertTrue(granite instanceof net.minecraft.world.item.BlockItem, "asteroid_granite is not a block item of ours: " + granite);
        List<Component> rock = tooltip(granite);
        helper.assertTrue(rock.size() == 1, "the Asteroid Granite shows more than its name: " + rock);
        List<Component> plate = tooltip(ModMaterials.PLATE.get());
        int said = 0;
        for (Component line : plate) {
            if (line.getContents() instanceof TranslatableContents translatable && translatable.getKey().equals("item.void_reclaimer.plate.tooltip")) {
                said++;
            }
        }
        helper.assertTrue(said == 1, "the Plate's line is shown " + said + " times: " + plate);
        helper.succeed();
    }

    /** A material with no line of its own adds nothing under its name. */
    @GameTest(template = "empty")
    public static void aMaterialWithNoLineShowsOnlyItsName(GameTestHelper helper) {
        List<Component> lines = tooltip(ModMaterials.CRUSHED_CRYO_ICE.get());
        helper.assertTrue(lines.size() == 1, "Crushed Cryo-Ice shows more than its name: " + lines);
        helper.succeed();
    }
}
