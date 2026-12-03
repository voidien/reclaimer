package com.voidreclaimer.client.debug;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CrafterScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.DispenserScreen;
import net.minecraft.client.gui.screens.inventory.HopperScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.CrafterMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Vanilla's own container screens with made-up contents, under {@code /vrphoto screen vanilla_*}: the "twins" the UI redo looks at to draw
 * vanilla's screens in kit 3 ({@code docs/design/ui.md}, the vanilla kit 3 bullet), with no block to place and fill first. Each opens vanilla's
 * screen class over a client-side stub menu with {@link DebugScreens#FAKE_ID}, as our own twins in {@link DebugScreens} do, so a click sends
 * a container id the server ignores and nothing made up reaches a save.
 *
 * <p>Every Minecraft object (a stack, a container, a menu, a title) is built inside the maker methods, never in a static field: the unit
 * tests read {@link #ENTRIES} ({@code VanillaScreensTest}, {@code DebugScreensTest}) without booting Minecraft. Each later PR of the vanilla
 * kit 3 plan adds its own screen's makers here, and its kit mixin's row to {@code VanillaScreensTest.COVERS}.
 */
public final class VanillaScreens {
    /** The disabled crafter slots of the made-up crafter: two, so both a locked and an open slot show beside each other. */
    static final int[] CRAFTER_DISABLED = {1, 5};
    /** The crafter's data slot that says it is powered ({@code CrafterMenu}: nine slot flags, then this). */
    static final int CRAFTER_POWERED_DATA = 9;
    /** The made-up crafting table's grid slots (the menu's 1 to 9, row by row) that hold cobblestone, and those that hold a stick: a stone pickaxe. */
    static final int[] CRAFTING_STONE = {1, 2, 3};
    static final int[] CRAFTING_STICKS = {5, 8};
    /** The made-up crafter's grid: iron ingots laid out as a bucket, clear of the disabled slots. */
    static final int[] CRAFTER_FILLED = {0, 2, 4};

    /** In the order the list says them, after {@link DebugScreens#OWN}. */
    public static final List<DebugScreens.Entry> ENTRIES = List.of(
            new DebugScreens.Entry("vanilla_chest", "vanilla's chest screen over three rows of made-up stacks, some wells left empty", mc -> chest(mc, 3),
                    List.of(new DebugScreens.State("1", "one row, a size no vanilla block opens but mods' chests do", mc -> chest(mc, 1)),
                            new DebugScreens.State("3", "three rows, a single chest or a barrel", mc -> chest(mc, 3)),
                            new DebugScreens.State("6", "six rows, a large chest", mc -> chest(mc, 6)))),
            new DebugScreens.Entry("vanilla_shulker", "vanilla's shulker box screen, its 27 slots mostly full", VanillaScreens::shulker),
            new DebugScreens.Entry("vanilla_dispenser", "vanilla's dispenser screen, its 3 by 3 grid mostly full (a dropper's is the same)", VanillaScreens::dispenser),
            new DebugScreens.Entry("vanilla_hopper", "vanilla's hopper screen, three of its five slots full", VanillaScreens::hopper),
            new DebugScreens.Entry("vanilla_crafting", "vanilla's crafting table screen: a stone pickaxe laid out on its grid and in its result",
                    VanillaScreens::crafting),
            new DebugScreens.Entry("vanilla_crafter", "vanilla's crafter screen, unpowered: a bucket laid out, two slots disabled and the bucket in its result",
                    mc -> crafter(mc, false),
                    List.of(new DebugScreens.State("powered", "the same crafter powered: the redstone arrow lit", mc -> crafter(mc, true)))));

    private VanillaScreens() {}

    /** Whether slot {@code slot} of a made-up container gets a stack: three of every four, so empty wells show between full ones. */
    static boolean stocked(int slot) {
        return slot % 4 != 3;
    }

    /** A container of {@code size} with made-up stacks in the slots {@link #stocked} picks, and in the first {@code most} of them only. */
    private static SimpleContainer stock(int size, int most) {
        Item[] pool = {Items.IRON_INGOT, Items.COPPER_INGOT, Items.REDSTONE, Items.OAK_LOG, Items.BREAD, Items.DIAMOND, Items.COBBLESTONE, Items.GLASS};
        int[] counts = {64, 48, 37, 7, 1, 3, 64, 20};
        SimpleContainer container = new SimpleContainer(size);
        for (int slot = 0; slot < Math.min(size, most); slot++) {
            if (stocked(slot)) {
                container.setItem(slot, new ItemStack(pool[slot % pool.length], counts[slot % counts.length]));
            }
        }
        return container;
    }

    private static Screen chest(Minecraft mc, int rows) {
        MenuType<ChestMenu> type = switch (rows) {
            case 1 -> MenuType.GENERIC_9x1;
            case 6 -> MenuType.GENERIC_9x6;
            default -> MenuType.GENERIC_9x3;
        };
        int size = rows * 9;
        ChestMenu menu = new ChestMenu(type, DebugScreens.FAKE_ID, mc.player.getInventory(), stock(size, size), rows);
        return new ContainerScreen(menu, mc.player.getInventory(), Component.translatable(rows == 6 ? "container.chestDouble" : "container.chest"));
    }

    private static Screen shulker(Minecraft mc) {
        ShulkerBoxMenu menu = new ShulkerBoxMenu(DebugScreens.FAKE_ID, mc.player.getInventory(), stock(27, 27));
        return new ShulkerBoxScreen(menu, mc.player.getInventory(), Component.translatable("container.shulkerBox"));
    }

    private static Screen dispenser(Minecraft mc) {
        DispenserMenu menu = new DispenserMenu(DebugScreens.FAKE_ID, mc.player.getInventory(), stock(9, 9));
        return new DispenserScreen(menu, mc.player.getInventory(), Component.translatable("container.dispenser"));
    }

    private static Screen hopper(Minecraft mc) {
        HopperMenu menu = new HopperMenu(DebugScreens.FAKE_ID, mc.player.getInventory(), stock(5, 3));
        return new HopperScreen(menu, mc.player.getInventory(), Component.translatable("container.hopper"));
    }

    /**
     * The crafting table's client menu with a stone pickaxe laid out and in its result: a client's menu never works its recipe out itself
     * (its level access is none), so the result is set as the server's sync would set it. The screen's recipe book makes this stub the
     * player's open menu, as vanilla's does; closing the screen puts the player's own inventory menu back, as for every twin.
     */
    private static Screen crafting(Minecraft mc) {
        CraftingMenu menu = new CraftingMenu(DebugScreens.FAKE_ID, mc.player.getInventory());
        for (int slot : CRAFTING_STONE) {
            menu.getSlot(slot).set(new ItemStack(Items.COBBLESTONE));
        }
        for (int slot : CRAFTING_STICKS) {
            menu.getSlot(slot).set(new ItemStack(Items.STICK));
        }
        // The result slot comes first (CraftingMenu: the result, the grid, then the player's 36).
        menu.getSlot(0).set(new ItemStack(Items.STONE_PICKAXE));
        return new CraftingScreen(menu, mc.player.getInventory(), Component.translatable("container.crafting"));
    }

    /**
     * The crafter's client menu (its own crafting grid and data), with its disabled slots and power set through the menu's data slots, as the
     * server's sync sets them: {@code setSlotState} would also send the change on.
     */
    private static Screen crafter(Minecraft mc, boolean powered) {
        CrafterMenu menu = new CrafterMenu(DebugScreens.FAKE_ID, mc.player.getInventory());
        for (int slot : CRAFTER_DISABLED) {
            menu.setData(slot, 1);
        }
        if (powered) {
            menu.setData(CRAFTER_POWERED_DATA, 1);
        }
        for (int slot : CRAFTER_FILLED) {
            menu.getSlot(slot).set(new ItemStack(Items.IRON_INGOT, 12));
        }
        // The result slot comes last (the grid, the player's 36, then the result); a client's crafter never works its recipe out itself.
        menu.getSlot(menu.slots.size() - 1).set(new ItemStack(Items.BUCKET));
        return new CrafterScreen(menu, mc.player.getInventory(), Component.translatable("container.crafter"));
    }
}
