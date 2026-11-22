package com.voidreclaimer.gametest;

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
        shows(helper, ModItems.MECH_SHELL.get(), "mech_shell");
        shows(helper, ModItems.SHIP_SHELL.get(), "ship_shell");
        shows(helper, ModItems.SHUTTLE_SHELL.get(), "shuttle_shell");
        shows(helper, ModItems.TITAN_SHELL.get(), "titan_shell");
        shows(helper, ModItems.COLOSSUS_SHELL.get(), "colossus_shell");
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
