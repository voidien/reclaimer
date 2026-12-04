package com.voidreclaimer.client.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.input.ClientInventoryController;
import com.voidreclaimer.mixin.CreativeModeInventoryScreenAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.BeaconScreen;
import net.minecraft.client.gui.screens.inventory.BlastFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen;
import net.minecraft.client.gui.screens.inventory.CartographyTableScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CrafterScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.DispenserScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.client.gui.screens.inventory.FurnaceScreen;
import net.minecraft.client.gui.screens.inventory.GrindstoneScreen;
import net.minecraft.client.gui.screens.inventory.HopperScreen;
import net.minecraft.client.gui.screens.inventory.HorseInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.LecternScreen;
import net.minecraft.client.gui.screens.inventory.LoomScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.client.gui.screens.inventory.SmithingScreen;
import net.minecraft.client.gui.screens.inventory.SmokerScreen;
import net.minecraft.client.gui.screens.inventory.StonecutterScreen;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.animal.horse.Variant;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.BlastFurnaceMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.CrafterMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.HorseInventoryMenu;
import net.minecraft.world.inventory.LecternMenu;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.inventory.SmokerMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.minecraft.world.level.saveddata.maps.MapId;

/**
 * Vanilla's own container screens with made-up contents, under {@code /vrphoto screen vanilla_*}: the "twins" the UI redo looks at to draw
 * vanilla's screens in kit 3 ({@code docs/design/ui.md}, the vanilla kit 3 bullet), with no block to place and fill first. Each opens vanilla's
 * screen class over a client-side stub menu with {@link DebugScreens#FAKE_ID}, as our own twins in {@link DebugScreens} do, so a click sends
 * a container id the server ignores and nothing made up reaches a save. The two exceptions are LIVE and say so in their about text:
 * {@code vanilla_inventory} is vanilla's inventory over the player's real {@code inventoryMenu}, and {@code vanilla_creative} the creative
 * inventory over it (in creative only), so each is looked at in a copy of the save.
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

    /**
     * A made-up furnace's four data slots ({@code AbstractFurnaceMenu}: the fuel's burn time left, the fuel's whole burn time, the cook's
     * progress and the cook's whole time), for a burning furnace: the flame at 60% and the arrow half full.
     */
    static final int[] FURNACE_BURNING = {120, 200, 100, 200};
    /** The same for a furnace at the end of a cook: the flame full and the arrow full, its tip lit. */
    static final int[] FURNACE_DONE = {200, 200, 200, 200};
    /** The same for an idle furnace: no flame, an empty arrow. */
    static final int[] FURNACE_IDLE = {0, 0, 0, 0};

    /**
     * A made-up brewing stand's two data slots ({@code BrewingStandMenu}: the brew's ticks left of 400, then the fuel of 20), for a stand
     * halfway through a brew with half its fuel: the arrow half full, the trough half lit.
     */
    static final int[] BREWING_HALF = {200, 10};

    /**
     * The made-up enchanting table's three costs, in levels ({@code EnchantmentMenu.costs}): the first cheap, the third vanilla's highest, so
     * a player between 15 and 29 levels (the look sets 20) can take the first two and finds the third too dear.
     */
    static final int[] ENCHANTING_COSTS = {1, 15, 30};
    /** Its lapis: three, enough for every option, so only the player's levels stop one. */
    static final int ENCHANTING_LAPIS = 3;
    /** The level of each option's clue, the tooltip's "Sharpness I", "Unbreaking II" and "Looting III". */
    static final int[] ENCHANTING_CLUE_LEVELS = {1, 2, 3};
    /** The made-up beacon's levels ({@code BeaconMenu}'s first data slot): a full pyramid, every effect button live and the secondary row too. */
    static final int BEACON_FULL = 4;
    /** The same for a beacon on one layer: only the first primary row live, the rest of the buttons inactive. */
    static final int BEACON_ONE_LAYER = 1;

    /** The made-up anvil's looks ({@link #anvil}): a repair it takes, one too expensive, inputs that make nothing, and nothing in it. */
    static final int ANVIL_REPAIR = 0;
    static final int ANVIL_EXPENSIVE = 1;
    static final int ANVIL_ERROR = 2;
    static final int ANVIL_EMPTY = 3;
    /** A sword's repair cost past which one more repair costs 40 levels or more: "Too Expensive!" ({@code AnvilMenu.createResult}). */
    static final int ANVIL_WORN_OUT = 39;
    /** The made-up smithing table's looks ({@link #smithing}): an upgrade it takes, inputs no recipe takes, and only the template in. */
    static final int SMITHING_UPGRADE = 0;
    static final int SMITHING_ERROR = 1;
    static final int SMITHING_TEMPLATE = 2;
    /**
     * The made-up cartography table's looks ({@link #cartography}): the map alone, with an empty map (two copies), with paper (scaled out)
     * and with a glass pane (locked).
     */
    static final int CARTOGRAPHY_MAP = 0;
    static final int CARTOGRAPHY_COPY = 1;
    static final int CARTOGRAPHY_SCALE = 2;
    static final int CARTOGRAPHY_LOCKED = 3;
    /**
     * The made-up filled map's number: one no world here has drawn, so the client has no map data for it and the preview shows its kit
     * cards empty (a real map's pixels show on a real table).
     */
    static final int MADE_UP_MAP = 999_999;
    /** The made-up stonecutter's chosen recipe, of those its input gives: one in the first row, so it shows lit without a scroll. */
    static final int STONECUTTER_CHOSEN = 2;
    /** The made-up loom's looks ({@link #loom}): a white banner and red dye with a pattern chosen, a banner with six layers, nothing in it. */
    static final int LOOM_PATTERN = 0;
    static final int LOOM_FULL = 1;
    static final int LOOM_EMPTY = 2;
    /** The made-up loom's chosen pattern, of those a banner takes with no pattern item: one in the second row. */
    static final int LOOM_CHOSEN = 5;
    /** The made-up trader's trades: more than the seven rows the list shows, so its thumb is live. */
    static final int MERCHANT_OFFERS = 9;
    /** The trades that show each mark: one with two payments, one at a discount (its old price struck through), one sold out. */
    static final int MERCHANT_TWO_COSTS = 1;
    static final int MERCHANT_DISCOUNTED = 2;
    static final int MERCHANT_SOLD_OUT = 3;
    /** The discount on {@link #MERCHANT_DISCOUNTED}, off its price of {@link #MERCHANT_DISCOUNT_PRICE} emeralds. */
    static final int MERCHANT_DISCOUNT = 10;
    static final int MERCHANT_DISCOUNT_PRICE = 24;
    /** The trader's level (an apprentice) and its experience: 40, between the level's 10 and the next's 70, so the bar is half full. */
    static final int MERCHANT_LEVEL = 2;
    static final int MERCHANT_XP = 40;
    /** The experience the chosen first trade gives, so the part of the bar the trade in the wells would add shows (17 of the 102 px). */
    static final int MERCHANT_TRADE_XP = 10;

    /** A donkey's or a mule's chest columns ({@code AbstractChestedHorse.getInventoryColumns}): five, the widest chest the screen shows. */
    static final int DONKEY_COLUMNS = 5;
    /** The made-up llama's chest columns: a llama of strength 3 (a llama's are its strength, 1 to 5), so its chest is narrower than a donkey's. */
    static final int LLAMA_COLUMNS = 3;

    /** The made-up book on the lectern: three pages, so its first shows only the forward arrow, its middle both and its last only back. */
    static final int LECTERN_PAGES = 3;
    /** The pages the twin opens at ({@code LecternMenu}'s one data slot, counted from 0): the first, and the middle one with both arrows. */
    static final int LECTERN_FIRST = 0;
    static final int LECTERN_MIDDLE = 1;

    /** The creative tabs the twin opens on, by registry id: vanilla's building blocks (an item tab), search, survival inventory, and ours. */
    static final String CREATIVE_ITEMS_TAB = "minecraft:building_blocks";
    static final String CREATIVE_SEARCH_TAB = "minecraft:search";
    static final String CREATIVE_INVENTORY_TAB = "minecraft:inventory";
    static final String CREATIVE_OUR_TAB = VoidReclaimer.MOD_ID + ":main";
    /** What the creative twin says outside creative, where vanilla's creative screen swaps itself for the survival inventory. */
    static final String CREATIVE_ONLY = "vanilla_creative opens only in creative: /gamemode creative first (in a copy of the save)";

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
                    List.of(new DebugScreens.State("powered", "the same crafter powered: the redstone arrow lit", mc -> crafter(mc, true)))),
            new DebugScreens.Entry("vanilla_furnace", "vanilla's furnace screen smelting raw iron: the flame at 60%, the arrow half full",
                    mc -> furnace(mc, FURNACE_BURNING),
                    List.of(new DebugScreens.State("idle", "the same furnace out of fuel and not cooking: no flame, an empty arrow", mc -> furnace(mc, FURNACE_IDLE)),
                            new DebugScreens.State("done", "the same furnace at the end of a cook: the flame and the arrow full", mc -> furnace(mc, FURNACE_DONE)))),
            new DebugScreens.Entry("vanilla_blast_furnace", "vanilla's blast furnace screen smelting raw gold: the flame at 60%, the arrow half full",
                    VanillaScreens::blastFurnace),
            new DebugScreens.Entry("vanilla_smoker", "vanilla's smoker screen cooking beef: the flame at 60%, the arrow half full", VanillaScreens::smoker),
            new DebugScreens.Entry("vanilla_brewing", "vanilla's brewing stand screen brewing three water bottles with nether wart: half its fuel, the arrow half full",
                    mc -> brewing(mc, true),
                    List.of(new DebugScreens.State("empty", "the same stand empty, out of fuel and not brewing: the hints over the empty wells", mc -> brewing(mc, false)))),
            new DebugScreens.Entry("vanilla_enchanting", "vanilla's enchanting table screen with a diamond sword and three lapis: options of 1, 15 and 30 levels "
                    + "(at 15 to 29 levels the third is too dear)", mc -> enchanting(mc, true),
                    List.of(new DebugScreens.State("empty", "the same table with nothing in it: three empty rows, the book closed", mc -> enchanting(mc, false)))),
            new DebugScreens.Entry("vanilla_beacon", "vanilla's beacon screen on a full pyramid: Speed and Regeneration chosen, an iron ingot paid, the confirm live",
                    mc -> beacon(mc, BEACON_FULL, true),
                    List.of(new DebugScreens.State("one_layer", "the same beacon on one layer, nothing chosen or paid: the higher rows and the confirm inactive",
                            mc -> beacon(mc, BEACON_ONE_LAYER, false)))),
            new DebugScreens.Entry("vanilla_anvil", "vanilla's anvil screen repairing a worn diamond sword with two diamonds: the repaired sword in its result and its cost",
                    mc -> anvil(mc, ANVIL_REPAIR),
                    List.of(new DebugScreens.State("expensive", "the same repair on a sword worked too often: \"Too Expensive!\", no result, the refused mark",
                                    mc -> anvil(mc, ANVIL_EXPENSIVE)),
                            new DebugScreens.State("error", "a diamond sword with an iron ingot, which makes nothing: the refused mark over the arrow",
                                    mc -> anvil(mc, ANVIL_ERROR)),
                            new DebugScreens.State("empty", "the anvil empty: the rename field's dim face, nothing to type", mc -> anvil(mc, ANVIL_EMPTY)))),
            new DebugScreens.Entry("vanilla_smithing", "vanilla's smithing table screen upgrading a diamond chestplate to netherite: the result, the armour stand wearing it",
                    mc -> smithing(mc, SMITHING_UPGRADE),
                    List.of(new DebugScreens.State("error", "a diamond chestplate with an iron ingot, which no recipe takes: the refused mark over the arrow",
                                    mc -> smithing(mc, SMITHING_ERROR)),
                            new DebugScreens.State("template", "only the template in: the empty slots' cycling icons", mc -> smithing(mc, SMITHING_TEMPLATE)))),
            new DebugScreens.Entry("vanilla_grindstone", "vanilla's grindstone screen disenchanting a diamond pickaxe with Efficiency III: the plain pickaxe in its result",
                    mc -> grindstone(mc, false),
                    List.of(new DebugScreens.State("error", "a diamond sword and a diamond pickaxe, which do not merge: no result, the refused mark over the arrow",
                            mc -> grindstone(mc, true)))),
            new DebugScreens.Entry("vanilla_cartography", "vanilla's cartography table screen with a made-up filled map alone: the map's card, empty (the client has no data for a made-up map)",
                    mc -> cartography(mc, CARTOGRAPHY_MAP),
                    List.of(new DebugScreens.State("copy", "the map with an empty map: the two copies' cards, two maps in the result", mc -> cartography(mc, CARTOGRAPHY_COPY)),
                            new DebugScreens.State("scale", "the map with paper: the scaled map's card, its dashed outline round the wider area",
                                    mc -> cartography(mc, CARTOGRAPHY_SCALE)),
                            new DebugScreens.State("locked", "the map with a glass pane: the map's card and the padlock", mc -> cartography(mc, CARTOGRAPHY_LOCKED)))),
            new DebugScreens.Entry("vanilla_stonecutter", "vanilla's stonecutter screen cutting stone: its recipes fit in three rows, one chosen, the scroll thumb dim",
                    mc -> stonecutter(mc, false),
                    List.of(new DebugScreens.State("long", "cobbled deepslate: more recipes than three rows, the scroll thumb live",
                            mc -> stonecutter(mc, true)))),
            new DebugScreens.Entry("vanilla_loom", "vanilla's loom screen with a white banner and red dye: its patterns over more rows than show, one chosen, the preview",
                    mc -> loom(mc, LOOM_PATTERN),
                    List.of(new DebugScreens.State("full", "a banner with six layers already: no patterns, the refused mark over the result, the thumb dim",
                                    mc -> loom(mc, LOOM_FULL)),
                            new DebugScreens.State("empty", "nothing in it: the banner's, the dye's and the pattern's ghost glyphs, the thumb dim",
                                    mc -> loom(mc, LOOM_EMPTY)))),
            new DebugScreens.Entry("vanilla_merchant", "vanilla's villager trade screen, an apprentice half way up its level: nine trades (the list scrolls), one with two payments, one discounted, one sold out; the first chosen and paid for, its result and the level it adds",
                    mc -> merchant(mc, false),
                    List.of(new DebugScreens.State("sold_out", "the first trade sold out and nothing paid: the cross over the arrow",
                            mc -> merchant(mc, true)))),
            new DebugScreens.Entry("vanilla_horse", "vanilla's horse screen over a tame white horse with nothing on: the saddle's and the armour's hints over their empty wells, the horse in its preview",
                    mc -> horse(mc, false),
                    List.of(new DebugScreens.State("saddled", "the same horse with a saddle and iron horse armour in their slots: no hints",
                            mc -> horse(mc, true)))),
            new DebugScreens.Entry("vanilla_donkey", "vanilla's horse screen over a tame donkey carrying a chest: its five columns of made-up stacks in their pane, the saddle's hint, no armour slot",
                    mc -> donkey(mc, true),
                    List.of(new DebugScreens.State("no_chest", "the same donkey with no chest: no chest pane, only the saddle slot", mc -> donkey(mc, false)))),
            new DebugScreens.Entry("vanilla_llama", "vanilla's horse screen over a tame llama of strength 3 carrying a chest: three columns of made-up stacks, the carpet's hint, no saddle slot",
                    mc -> llama(mc, false),
                    List.of(new DebugScreens.State("carpet", "the same llama wearing a red carpet: no hint", mc -> llama(mc, true)))),
            new DebugScreens.Entry("vanilla_lectern", "vanilla's lectern screen over a made-up written book of three pages, at its first: the page indicator, a page of text, the forward arrow, and Done and Take Book in survival (Done alone in adventure)",
                    mc -> lectern(mc, LECTERN_FIRST),
                    List.of(new DebugScreens.State("middle", "the same book at its middle page: both arrows, a word in dark blue and one in gold (the book's own colours, kept)",
                            mc -> lectern(mc, LECTERN_MIDDLE)))),
            new DebugScreens.Entry("vanilla_inventory", "LIVE: vanilla's survival inventory over your real inventory (not made up: a click moves real items; look in a copy of the save), the effect column showing only effects you really have; in survival (creative opens the creative inventory)",
                    VanillaScreens::inventory),
            new DebugScreens.Entry("vanilla_creative", "LIVE: vanilla's creative inventory over your real inventory (not made up: a click moves, makes or bins real items; look in a copy of the save), on the building blocks tab with every tab of the page round it; in creative only (outside creative it says so and opens nothing)",
                    mc -> creative(mc, CREATIVE_ITEMS_TAB),
                    List.of(new DebugScreens.State("search", "the search tab: the search box's face and the scroll strip", mc -> creative(mc, CREATIVE_SEARCH_TAB)),
                            new DebugScreens.State("inventory", "the survival inventory tab: the armour, offhand, inventory and hotbar wells, the model's pane and the bin",
                                    mc -> creative(mc, CREATIVE_INVENTORY_TAB)),
                            new DebugScreens.State("ours", "Void Reclaimer's own tab, on whichever page it falls (past ten tabs NeoForge's page buttons show)",
                                    mc -> creative(mc, CREATIVE_OUR_TAB)))));

    private VanillaScreens() {}

    /** Whether slot {@code slot} of a made-up container gets a stack: three of every four, so empty wells show between full ones. */
    static boolean stocked(int slot) {
        return slot % 4 != 3;
    }

    /** The made-up stack of slot {@code slot} of a container, or empty where {@link #stocked} leaves the well bare. */
    static ItemStack madeUpStack(int slot) {
        Item[] pool = {Items.IRON_INGOT, Items.COPPER_INGOT, Items.REDSTONE, Items.OAK_LOG, Items.BREAD, Items.DIAMOND, Items.COBBLESTONE, Items.GLASS};
        int[] counts = {64, 48, 37, 7, 1, 3, 64, 20};
        return stocked(slot) ? new ItemStack(pool[slot % pool.length], counts[slot % counts.length]) : ItemStack.EMPTY;
    }

    /** A container of {@code size} with made-up stacks in the slots {@link #stocked} picks, and in the first {@code most} of them only. */
    private static SimpleContainer stock(int size, int most) {
        SimpleContainer container = new SimpleContainer(size);
        for (int slot = 0; slot < Math.min(size, most); slot++) {
            container.setItem(slot, madeUpStack(slot));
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
        ChestMenu menu = new ChestMenu(type, DebugScreens.FAKE_ID, TwinOptions.inventory(mc), stock(size, size), rows);
        return new ContainerScreen(menu, TwinOptions.inventory(mc), Component.translatable(rows == 6 ? "container.chestDouble" : "container.chest"));
    }

    private static Screen shulker(Minecraft mc) {
        ShulkerBoxMenu menu = new ShulkerBoxMenu(DebugScreens.FAKE_ID, TwinOptions.inventory(mc), stock(27, 27));
        return new ShulkerBoxScreen(menu, TwinOptions.inventory(mc), Component.translatable("container.shulkerBox"));
    }

    private static Screen dispenser(Minecraft mc) {
        DispenserMenu menu = new DispenserMenu(DebugScreens.FAKE_ID, TwinOptions.inventory(mc), stock(9, 9));
        return new DispenserScreen(menu, TwinOptions.inventory(mc), Component.translatable("container.dispenser"));
    }

    private static Screen hopper(Minecraft mc) {
        HopperMenu menu = new HopperMenu(DebugScreens.FAKE_ID, TwinOptions.inventory(mc), stock(5, 3));
        return new HopperScreen(menu, TwinOptions.inventory(mc), Component.translatable("container.hopper"));
    }

    /**
     * The crafting table's client menu with a stone pickaxe laid out and in its result: a client's menu never works its recipe out itself
     * (its level access is none), so the result is set as the server's sync would set it. The screen's recipe book makes this stub the
     * player's open menu, as vanilla's does; closing the screen puts the player's own inventory menu back, as for every twin.
     */
    private static Screen crafting(Minecraft mc) {
        CraftingMenu menu = new CraftingMenu(DebugScreens.FAKE_ID, TwinOptions.inventory(mc));
        for (int slot : CRAFTING_STONE) {
            menu.getSlot(slot).set(new ItemStack(Items.COBBLESTONE));
        }
        for (int slot : CRAFTING_STICKS) {
            menu.getSlot(slot).set(new ItemStack(Items.STICK));
        }
        // The result slot comes first (CraftingMenu: the result, the grid, then the player's 36).
        menu.getSlot(0).set(new ItemStack(Items.STONE_PICKAXE));
        return new CraftingScreen(menu, TwinOptions.inventory(mc), Component.translatable("container.crafting"));
    }

    /**
     * A made-up furnace's slots and data: the input, the fuel and the result (the menu's 0, 1 and 2) filled, and its four data slots set as
     * the server's sync sets them ({@link #FURNACE_BURNING}, {@link #FURNACE_IDLE}, {@link #FURNACE_DONE}). The idle furnace has no fuel.
     */
    private static <T extends AbstractFurnaceMenu> T stockFurnace(T menu, int[] data, Item input, Item result) {
        menu.getSlot(0).set(new ItemStack(input, 12));
        if (data[0] > 0) {
            menu.getSlot(1).set(new ItemStack(Items.COAL, 5));
        }
        menu.getSlot(2).set(new ItemStack(result, 4));
        for (int index = 0; index < data.length; index++) {
            menu.setData(index, data[index]);
        }
        return menu;
    }

    private static Screen furnace(Minecraft mc, int[] data) {
        FurnaceMenu menu = stockFurnace(new FurnaceMenu(DebugScreens.FAKE_ID, TwinOptions.inventory(mc)), data, Items.RAW_IRON, Items.IRON_INGOT);
        return new FurnaceScreen(menu, TwinOptions.inventory(mc), Component.translatable("container.furnace"));
    }

    private static Screen blastFurnace(Minecraft mc) {
        BlastFurnaceMenu menu = stockFurnace(new BlastFurnaceMenu(DebugScreens.FAKE_ID, TwinOptions.inventory(mc)), FURNACE_BURNING,
                Items.RAW_GOLD, Items.GOLD_INGOT);
        return new BlastFurnaceScreen(menu, TwinOptions.inventory(mc), Component.translatable("container.blast_furnace"));
    }

    private static Screen smoker(Minecraft mc) {
        SmokerMenu menu = stockFurnace(new SmokerMenu(DebugScreens.FAKE_ID, TwinOptions.inventory(mc)), FURNACE_BURNING, Items.BEEF,
                Items.COOKED_BEEF);
        return new SmokerScreen(menu, TwinOptions.inventory(mc), Component.translatable("container.smoker"));
    }

    /**
     * The brewing stand's client menu: with {@code stocked}, three water bottles, nether wart and blaze powder, and its two data slots set as
     * the server's sync sets them ({@link #BREWING_HALF}); without, nothing in it and both data slots 0.
     */
    private static Screen brewing(Minecraft mc, boolean stocked) {
        BrewingStandMenu menu = new BrewingStandMenu(DebugScreens.FAKE_ID, TwinOptions.inventory(mc));
        if (stocked) {
            // The bottles first (BrewingStandMenu: the three bottles, the ingredient, the fuel, then the player's 36).
            for (int slot = 0; slot < 3; slot++) {
                menu.getSlot(slot).set(PotionContents.createItemStack(Items.POTION, Potions.WATER));
            }
            menu.getSlot(3).set(new ItemStack(Items.NETHER_WART, 5));
            menu.getSlot(4).set(new ItemStack(Items.BLAZE_POWDER, 3));
            for (int index = 0; index < BREWING_HALF.length; index++) {
                menu.setData(index, BREWING_HALF[index]);
            }
        }
        return new BrewingStandScreen(menu, TwinOptions.inventory(mc), Component.translatable("container.brewing"));
    }

    /**
     * The enchanting table's client menu: with {@code stocked}, a diamond sword and lapis ({@link #ENCHANTING_LAPIS}) and its data slots set as
     * the server's sync sets them: the three costs ({@link #ENCHANTING_COSTS}), then each option's clue, Sharpness, Unbreaking and Looting at
     * {@link #ENCHANTING_CLUE_LEVELS} (by their ids in the client's registry, as the tooltip reads them back). Without, nothing in it and every
     * cost 0. The menu's seed is the player's own, so the glyphs are the ones a real table shows them.
     */
    private static Screen enchanting(Minecraft mc, boolean stocked) {
        EnchantmentMenu menu = new EnchantmentMenu(DebugScreens.FAKE_ID, TwinOptions.inventory(mc));
        if (stocked) {
            // The item, then the lapis (EnchantmentMenu: the two, then the player's 36); a client's menu works out no costs itself.
            menu.getSlot(0).set(new ItemStack(Items.DIAMOND_SWORD));
            menu.getSlot(1).set(new ItemStack(Items.LAPIS_LAZULI, ENCHANTING_LAPIS));
            Registry<Enchantment> enchantments = mc.level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
            List<ResourceKey<Enchantment>> clues = List.of(Enchantments.SHARPNESS, Enchantments.UNBREAKING, Enchantments.LOOTING);
            for (int option = 0; option < 3; option++) {
                // The data slots: the three costs, the seed, the three clues, the three clue levels.
                menu.setData(option, ENCHANTING_COSTS[option]);
                menu.setData(4 + option, enchantments.getId(enchantments.getOrThrow(clues.get(option))));
                menu.setData(7 + option, ENCHANTING_CLUE_LEVELS[option]);
            }
        }
        return new EnchantmentScreen(menu, TwinOptions.inventory(mc), Component.translatable("container.enchant"));
    }

    /**
     * The beacon's client menu at {@code levels}, its data slots set as the server's sync sets them, after the screen is made so its listener
     * reads the chosen effects as it does in game; with {@code chosen}, an iron ingot in the payment slot and Speed and Regeneration
     * chosen (the confirm live, the secondary row's Speed II shown), without, nothing. The buttons take their state on the screen's first tick.
     */
    private static Screen beacon(Minecraft mc, int levels, boolean chosen) {
        BeaconMenu menu = new BeaconMenu(DebugScreens.FAKE_ID, TwinOptions.inventory(mc));
        BeaconScreen screen = new BeaconScreen(menu, TwinOptions.inventory(mc), Component.translatable("container.beacon"));
        menu.setData(0, levels);
        if (chosen) {
            menu.getSlot(0).set(new ItemStack(Items.IRON_INGOT));
            menu.setData(1, BeaconMenu.encodeEffect(MobEffects.MOVEMENT_SPEED));
            menu.setData(2, BeaconMenu.encodeEffect(MobEffects.REGENERATION));
        }
        return screen;
    }

    /**
     * The anvil's client menu: its inputs set as the server's sync sets them, and the menu works its result and cost out itself, as a
     * client's anvil does ({@code AnvilMenu.createResult}, which reads the client player's abilities, so in creative "Too Expensive!" never
     * shows). The repair is a worn diamond sword and two diamonds; the expensive one the same sword with a repair cost of
     * {@link #ANVIL_WORN_OUT}; the error a sword and an iron ingot, no repair material for it.
     */
    private static Screen anvil(Minecraft mc, int look) {
        // A menu that keeps every name to itself: opening, typing in or resizing the twin sends no rename.
        AnvilMenu menu = new TwinAnvilMenu(DebugScreens.FAKE_ID, TwinOptions.inventory(mc), TwinOptions.settings().anvilName() != null);
        if (look != ANVIL_EMPTY) {
            ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
            if (look != ANVIL_ERROR) {
                sword.setDamageValue(sword.getMaxDamage() * 3 / 4);
            }
            if (look == ANVIL_EXPENSIVE) {
                sword.set(DataComponents.REPAIR_COST, ANVIL_WORN_OUT);
            }
            menu.getSlot(0).set(sword);
            menu.getSlot(1).set(look == ANVIL_ERROR ? new ItemStack(Items.IRON_INGOT) : new ItemStack(Items.DIAMOND, 2));
        }
        return new AnvilScreen(menu, TwinOptions.inventory(mc), Component.translatable("container.repair"));
    }

    /**
     * The smithing table's client menu: its inputs set as the server's sync sets them, and the menu finds its recipe itself from the
     * client's recipes, as a client's smithing table does. The upgrade is a netherite upgrade template, a diamond chestplate and a netherite
     * ingot; the error the same with an iron ingot; the template look only the template, so the other two slots cycle their icons.
     */
    private static Screen smithing(Minecraft mc, int look) {
        SmithingMenu menu = new SmithingMenu(DebugScreens.FAKE_ID, TwinOptions.inventory(mc));
        menu.getSlot(0).set(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
        if (look != SMITHING_TEMPLATE) {
            menu.getSlot(1).set(new ItemStack(Items.DIAMOND_CHESTPLATE));
            menu.getSlot(2).set(new ItemStack(look == SMITHING_ERROR ? Items.IRON_INGOT : Items.NETHERITE_INGOT));
        }
        return new SmithingScreen(menu, TwinOptions.inventory(mc), Component.translatable("container.upgrade"));
    }

    /**
     * The grindstone's client menu: its inputs set as the server's sync sets them, and the menu works its result out itself, as a client's
     * grindstone does. The disenchant is a diamond pickaxe with Efficiency III alone (the plain pickaxe in the result); the error a diamond
     * sword and a diamond pickaxe, two different items, which make nothing.
     */
    private static Screen grindstone(Minecraft mc, boolean error) {
        GrindstoneMenu menu = new GrindstoneMenu(DebugScreens.FAKE_ID, TwinOptions.inventory(mc));
        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        if (error) {
            menu.getSlot(0).set(new ItemStack(Items.DIAMOND_SWORD));
            menu.getSlot(1).set(pickaxe);
        } else {
            pickaxe.enchant(mc.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY), 3);
            menu.getSlot(0).set(pickaxe);
        }
        return new GrindstoneScreen(menu, TwinOptions.inventory(mc), Component.translatable("container.grindstone_title"));
    }

    /**
     * The cartography table's client menu: a filled map of {@link #MADE_UP_MAP} in the map slot and the look's second input, set as the
     * server's sync sets them. A client's table never works its result out (its menu has no level), so the result is set as the server
     * would send it: two maps for a copy, the map for a scale or a lock.
     */
    private static Screen cartography(Minecraft mc, int look) {
        CartographyTableMenu menu = new CartographyTableMenu(DebugScreens.FAKE_ID, TwinOptions.inventory(mc));
        ItemStack map = new ItemStack(Items.FILLED_MAP);
        map.set(DataComponents.MAP_ID, new MapId(MADE_UP_MAP));
        TwinOptions.paintMap(mc);
        menu.getSlot(0).set(map);
        Item second = switch (look) {
            case CARTOGRAPHY_COPY -> Items.MAP;
            case CARTOGRAPHY_SCALE -> Items.PAPER;
            case CARTOGRAPHY_LOCKED -> Items.GLASS_PANE;
            default -> null;
        };
        if (second != null) {
            menu.getSlot(1).set(new ItemStack(second));
            menu.getSlot(CartographyTableMenu.RESULT_SLOT).set(map.copyWithCount(look == CARTOGRAPHY_COPY ? 2 : 1));
        }
        return new CartographyTableScreen(menu, TwinOptions.inventory(mc), Component.translatable("container.cartography_table"));
    }

    /**
     * The stonecutter's client menu: the screen is made first, so its listener hears the input go in, as in game; the menu finds the
     * input's recipes itself from the client's recipes, as a client's stonecutter does, and {@link #STONECUTTER_CHOSEN} is chosen as a
     * click on it chooses it (on this menu alone: nothing is sent). Stone's recipes fit in three rows; with {@code long}, cobbled deepslate's
     * run past them, so the scroll bar is live.
     */
    private static Screen stonecutter(Minecraft mc, boolean longList) {
        StonecutterMenu menu = new StonecutterMenu(DebugScreens.FAKE_ID, TwinOptions.inventory(mc));
        StonecutterScreen screen = new StonecutterScreen(menu, TwinOptions.inventory(mc), Component.translatable("container.stonecutter"));
        menu.getSlot(StonecutterMenu.INPUT_SLOT).set(new ItemStack(longList ? Items.COBBLED_DEEPSLATE : Items.STONE, 32));
        menu.clickMenuButton(mc.player, STONECUTTER_CHOSEN);
        return screen;
    }

    /**
     * The loom's client menu: the screen is made first, so its listener hears each input go in, as in game. {@link #LOOM_PATTERN} is a white
     * banner and red dye, the patterns any banner takes listed and {@link #LOOM_CHOSEN} chosen as a click on it chooses it (on this menu
     * alone), so the result and its preview show; {@link #LOOM_FULL} a banner with six layers already and red dye, which vanilla refuses;
     * {@link #LOOM_EMPTY} nothing in it.
     */
    private static Screen loom(Minecraft mc, int look) {
        LoomMenu menu = new LoomMenu(DebugScreens.FAKE_ID, TwinOptions.inventory(mc));
        LoomScreen screen = new LoomScreen(menu, TwinOptions.inventory(mc), Component.translatable("container.loom"));
        if (look == LOOM_EMPTY) {
            return screen;
        }
        ItemStack banner = new ItemStack(Items.WHITE_BANNER);
        if (look == LOOM_FULL) {
            HolderLookup.RegistryLookup<BannerPattern> patterns = mc.level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN);
            List<ResourceKey<BannerPattern>> six = List.of(BannerPatterns.STRIPE_BOTTOM, BannerPatterns.STRIPE_TOP, BannerPatterns.CROSS,
                    BannerPatterns.BORDER, BannerPatterns.CIRCLE_MIDDLE, BannerPatterns.TRIANGLES_BOTTOM);
            DyeColor[] colours = {DyeColor.BLUE, DyeColor.CYAN, DyeColor.BLACK, DyeColor.GRAY, DyeColor.LIGHT_BLUE, DyeColor.BLUE};
            BannerPatternLayers.Builder layers = new BannerPatternLayers.Builder();
            for (int index = 0; index < six.size(); index++) {
                Holder<BannerPattern> pattern = patterns.getOrThrow(six.get(index));
                layers.add(pattern, colours[index]);
            }
            banner.set(DataComponents.BANNER_PATTERNS, layers.build());
        }
        menu.getBannerSlot().set(banner);
        menu.getDyeSlot().set(new ItemStack(Items.RED_DYE, 8));
        if (look == LOOM_PATTERN) {
            menu.clickMenuButton(mc.player, LOOM_CHOSEN);
        }
        return screen;
    }

    /**
     * The crafter's client menu (its own crafting grid and data), with its disabled slots and power set through the menu's data slots, as the
     * server's sync sets them: {@code setSlotState} would also send the change on.
     */
    private static Screen crafter(Minecraft mc, boolean powered) {
        CrafterMenu menu = new CrafterMenu(DebugScreens.FAKE_ID, TwinOptions.inventory(mc));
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
        return new CrafterScreen(menu, TwinOptions.inventory(mc), Component.translatable("container.crafter"));
    }

    /**
     * The trade screen's client menu over a client-side trader ({@code MerchantMenu}'s own), with {@link #MERCHANT_OFFERS} made-up trades,
     * its level and experience set as the server's sync sets them. The screen chooses the first trade, as it does on opening; with
     * {@code soldOut} that trade is sold out and nothing is paid, otherwise its payment is in the wells, so the result and the part of the
     * level bar it would add show. Nothing is sent: the screen's own clicks go out with the fake container id.
     */
    private static Screen merchant(Minecraft mc, boolean soldOut) {
        MerchantMenu menu = new MerchantMenu(DebugScreens.FAKE_ID, TwinOptions.inventory(mc));
        MerchantOffers offers = new MerchantOffers();
        offers.add(new MerchantOffer(new ItemCost(Items.WHEAT, 20), Optional.empty(), new ItemStack(Items.EMERALD), 0, 16, MERCHANT_TRADE_XP, 0.05F));
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 5), Optional.of(new ItemCost(Items.COMPASS)), new ItemStack(Items.MAP), 0, 12, 5,
                0.05F));
        MerchantOffer discounted = new MerchantOffer(new ItemCost(Items.EMERALD, MERCHANT_DISCOUNT_PRICE), Optional.empty(),
                new ItemStack(Items.IRON_CHESTPLATE), 0, 12, 5, 0.2F);
        discounted.setSpecialPriceDiff(-MERCHANT_DISCOUNT);
        offers.add(discounted);
        MerchantOffer gone = new MerchantOffer(new ItemCost(Items.EMERALD), Optional.empty(), new ItemStack(Items.BREAD, 6), 0, 16, 1, 0.05F);
        gone.setToOutOfStock();
        offers.add(gone);
        offers.add(new MerchantOffer(new ItemCost(Items.COAL, 15), Optional.empty(), new ItemStack(Items.EMERALD), 0, 16, 2, 0.05F));
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD), Optional.empty(), new ItemStack(Items.APPLE, 4), 0, 16, 1, 0.05F));
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 4), Optional.empty(), new ItemStack(Items.BELL), 0, 12, 5, 0.05F));
        offers.add(new MerchantOffer(new ItemCost(Items.PAPER, 24), Optional.empty(), new ItemStack(Items.EMERALD), 0, 16, 2, 0.05F));
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD), Optional.empty(), new ItemStack(Items.ARROW, 16), 0, 12, 1, 0.05F));
        if (soldOut) {
            offers.get(0).setToOutOfStock();
        }
        menu.setOffers(offers);
        menu.setMerchantLevel(MERCHANT_LEVEL);
        menu.setXp(MERCHANT_XP);
        menu.setShowProgressBar(true);
        menu.setCanRestock(true);
        if (!soldOut) {
            menu.getSlot(0).set(new ItemStack(Items.WHEAT, 20));
        }
        return new MerchantScreen(menu, TwinOptions.inventory(mc), Component.translatable("entity.minecraft.villager.farmer"));
    }

    /**
     * The horse screen's client menu over {@code animal}, made here on the client and never added to the level, as the client opens it from the
     * server's packet ({@code ClientPacketListener.handleHorseScreenOpen}): the animal's saddle and chest in a container of
     * {@code AbstractHorse.getInventorySize(columns)} (the saddle in slot 0, the chest's stacks after it), its armour or carpet its own body
     * slot. A made-up chest's stacks are {@link #stock}'s. Nothing is sent: a click goes out with the fake container id.
     */
    private static HorseInventoryMenu horseMenu(Minecraft mc, AbstractHorse animal, int columns, boolean saddled) {
        animal.setTamed(true);
        SimpleContainer stacks = new SimpleContainer(AbstractHorse.getInventorySize(columns));
        if (saddled) {
            stacks.setItem(0, new ItemStack(Items.SADDLE));
        }
        SimpleContainer chest = stock(columns * 3, columns * 3);
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            stacks.setItem(1 + slot, chest.getItem(slot));
        }
        return new HorseInventoryMenu(DebugScreens.FAKE_ID, TwinOptions.inventory(mc), stacks, animal, columns);
    }

    /** A tame white horse: nothing on (the saddle's and the armour's hints), or {@code saddled} with a saddle and iron horse armour. */
    private static Screen horse(Minecraft mc, boolean saddled) {
        Horse horse = EntityType.HORSE.create(mc.level);
        horse.setVariant(Variant.WHITE);
        if (saddled) {
            horse.setBodyArmorItem(new ItemStack(Items.IRON_HORSE_ARMOR));
        }
        return new HorseInventoryScreen(horseMenu(mc, horse, 0, saddled), TwinOptions.inventory(mc), horse, 0);
    }

    /**
     * Vanilla's survival inventory, built as vanilla builds it: over the player's own {@code inventoryMenu} (container id 0), so it is LIVE,
     * not a picture, and a click moves real items (row n1203i-da-vkit-live-twins). The body inventory takes vanilla's place in survival
     * ({@code ClientInventoryController}), which lets this one screen through. No made-up effects are put on the player: the effect column
     * shows the ones the player really has (row n1203i-da-vkit-effects-look). In creative vanilla's {@code init} swaps it for the creative
     * inventory.
     */
    private static Screen inventory(Minecraft mc) {
        InventoryScreen screen = new InventoryScreen(mc.player);
        ClientInventoryController.letThrough(screen);
        return screen;
    }

    /**
     * Vanilla's creative inventory, built as vanilla builds it ({@code InventoryScreen.init}): over the player's own inventory and the
     * creative item picker, so it is LIVE, not a picture, and a click moves, makes or bins real items (row n1203i-da-vkit-live-twins). The
     * tab is set first ({@code selectedTab}, which vanilla keeps between openings), so {@code init} opens it and the page it is on. Outside
     * creative vanilla's {@code init} would swap it for the survival inventory, so it says so in chat and opens nothing.
     */
    @javax.annotation.Nullable
    private static Screen creative(Minecraft mc, String tab) {
        if (mc.gameMode == null || !mc.gameMode.hasInfiniteItems()) {
            mc.gui.getChat().addMessage(Component.literal(CREATIVE_ONLY));
            return null;
        }
        BuiltInRegistries.CREATIVE_MODE_TAB.getOptional(ResourceLocation.parse(tab))
                .ifPresent(CreativeModeInventoryScreenAccessor::void_reclaimer$setSelectedTab);
        return new CreativeModeInventoryScreen(mc.player, mc.player.connection.enabledFeatures(), mc.options.operatorItemsTab().get());
    }

    /**
     * The lectern's screen over a made-up written book of {@link #LECTERN_PAGES} pages, open at {@code page}: the book and the page are put in
     * the stub menu's container and data before the screen is built, so the screen's own listener reads them as the server's sync would.
     * Its arrows and Take Book send a button click with {@link DebugScreens#FAKE_ID}, which the server ignores, so the page does not turn:
     * the {@code middle} state shows the arrows a turn would.
     */
    private static Screen lectern(Minecraft mc, int page) {
        SimpleContainer lectern = new SimpleContainer(1);
        lectern.setItem(0, madeUpBook());
        SimpleContainerData data = new SimpleContainerData(1);
        data.set(0, page);
        LecternMenu menu = new LecternMenu(DebugScreens.FAKE_ID, lectern, data);
        return new LecternScreen(menu, TwinOptions.inventory(mc), Component.translatable("container.lectern"));
    }

    /** A written book of {@link #LECTERN_PAGES} made-up pages: plain text, one page with words in the book's own colours, and a full one. */
    private static ItemStack madeUpBook() {
        List<Filterable<Component>> pages = new ArrayList<>();
        pages.add(Filterable.passThrough(Component.literal("A made-up book on a made-up lectern, for the kit's look. Its words should read "
                + "on the panel in the kit's white, line by line, as a long page wraps at 114 pixels.")));
        pages.add(Filterable.passThrough(Component.literal("A book's own colours stay: a word in ")
                .append(Component.literal("dark blue").withStyle(ChatFormatting.DARK_BLUE))
                .append(Component.literal(" and one in "))
                .append(Component.literal("gold").withStyle(ChatFormatting.GOLD))
                .append(Component.literal(" keep theirs, whatever the kit does with the rest."))));
        StringBuilder full = new StringBuilder("A full page, to see the last of its fourteen lines above the arrows.");
        for (int line = 1; line <= 30; line++) {
            full.append(" Line ").append(line).append('.');
        }
        pages.add(Filterable.passThrough(Component.literal(full.toString())));
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Field notes"), "A reclaimer", 0, pages, true));
        return book;
    }

    /** A tame donkey carrying a chest of {@link #DONKEY_COLUMNS} columns, or none: the saddle's hint, and no armour slot either way. */
    private static Screen donkey(Minecraft mc, boolean chest) {
        AbstractChestedHorse donkey = EntityType.DONKEY.create(mc.level);
        donkey.setChest(chest);
        int columns = chest ? DONKEY_COLUMNS : 0;
        return new HorseInventoryScreen(horseMenu(mc, donkey, columns, false), TwinOptions.inventory(mc), donkey, columns);
    }

    /** A tame llama carrying a chest of {@link #LLAMA_COLUMNS} columns: the carpet's hint, or {@code carpet} wearing a red one. */
    private static Screen llama(Minecraft mc, boolean carpet) {
        Llama llama = EntityType.LLAMA.create(mc.level);
        llama.setChest(true);
        if (carpet) {
            llama.setBodyArmorItem(new ItemStack(Items.RED_CARPET));
        }
        return new HorseInventoryScreen(horseMenu(mc, llama, LLAMA_COLUMNS, false), TwinOptions.inventory(mc), llama, LLAMA_COLUMNS);
    }
}
