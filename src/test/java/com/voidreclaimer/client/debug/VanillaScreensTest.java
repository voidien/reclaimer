package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The vanilla twins of {@code /vrphoto screen} ({@link VanillaScreens}), and which twin shows each kit 3 mixin's screen. */
class VanillaScreensTest {
    /**
     * Each kit mixin of the client list ({@code void_reclaimer.mixins.json}, a name ending in {@code KitMixin}) and the twins that show
     * the screen it draws, so a restyle can be looked at with {@code /vrphoto screen}. A PR that adds a kit mixin adds its row here, or one
     * in {@link #EXEMPT}.
     */
    private static final Map<String, List<String>> COVERS = Map.ofEntries(
            Map.entry("ContainerScreenKitMixin", List.of("vanilla_chest")),
            Map.entry("ShulkerBoxScreenKitMixin", List.of("vanilla_shulker")),
            Map.entry("DispenserScreenKitMixin", List.of("vanilla_dispenser")),
            Map.entry("HopperScreenKitMixin", List.of("vanilla_hopper")),
            Map.entry("CraftingScreenKitMixin", List.of("vanilla_crafting")),
            Map.entry("CrafterScreenKitMixin", List.of("vanilla_crafter")),
            Map.entry("AbstractFurnaceScreenKitMixin", List.of("vanilla_furnace", "vanilla_blast_furnace", "vanilla_smoker")),
            Map.entry("BrewingStandScreenKitMixin", List.of("vanilla_brewing")),
            Map.entry("EnchantmentScreenKitMixin", List.of("vanilla_enchanting")),
            Map.entry("BeaconScreenKitMixin", List.of("vanilla_beacon")),
            Map.entry("AnvilScreenKitMixin", List.of("vanilla_anvil")),
            Map.entry("SmithingScreenKitMixin", List.of("vanilla_smithing")),
            Map.entry("GrindstoneScreenKitMixin", List.of("vanilla_grindstone")),
            Map.entry("CartographyTableScreenKitMixin", List.of("vanilla_cartography")),
            Map.entry("StonecutterScreenKitMixin", List.of("vanilla_stonecutter")),
            Map.entry("LoomScreenKitMixin", List.of("vanilla_loom")),
            Map.entry("MerchantScreenKitMixin", List.of("vanilla_merchant")),
            Map.entry("HorseInventoryScreenKitMixin", List.of("vanilla_horse", "vanilla_donkey", "vanilla_llama")),
            Map.entry("InventoryScreenKitMixin", List.of("vanilla_inventory")),
            Map.entry("BookViewScreenKitMixin", List.of("vanilla_lectern")),
            Map.entry("LecternScreenKitMixin", List.of("vanilla_lectern")),
            Map.entry("CreativeInventoryKitMixin", List.of("vanilla_creative")));

    /** The kit mixins with no twin of their own, and why: an abstract class its subclasses' twins show, a widget, a book. */
    private static final Map<String, String> EXEMPT = Map.of(
            "AbstractContainerScreenKitMixin", "the abstract base of every container screen: every twin shows it",
            "GuiGraphicsLabelKitMixin", "GuiGraphics, not a screen: the label funnel every kitted screen's labels go through",
            "BeaconButtonKitMixin", "a widget, the beacon's buttons' faces: vanilla_beacon shows them",
            "BeaconSpriteButtonKitMixin", "a widget, the beacon's confirm and cancel icons: vanilla_beacon shows them",
            "ItemCombinerScreenKitMixin", "abstract, the anvil's and the smithing table's base: vanilla_anvil and vanilla_smithing show it",
            "TradeOfferButtonKitMixin", "a widget, the trade screen's trade buttons' faces: vanilla_merchant shows them",
            "EffectColumnKitMixin", "abstract, the effect column of EffectRenderingInventoryScreen: vanilla_inventory and vanilla_creative show it",
            "PageButtonKitMixin", "a widget, the lectern book's page arrows: vanilla_lectern shows them");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** The kit mixins in the client list of {@code void_reclaimer.mixins.json}. */
    static Set<String> kitMixins(String json) {
        Set<String> names = new TreeSet<>();
        for (JsonElement name : JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("client")) {
            if (name.getAsString().endsWith("KitMixin")) {
                names.add(name.getAsString());
            }
        }
        return names;
    }

    /** What is wrong with the two maps against the kit mixins listed and the twins' names: empty when nothing is. */
    static Set<String> mappingProblems(Set<String> listed, Set<String> twins, Map<String, List<String>> covers, Map<String, String> exempt) {
        Set<String> problems = new TreeSet<>();
        for (String mixin : listed) {
            if (!covers.containsKey(mixin) && !exempt.containsKey(mixin)) {
                problems.add(mixin + " is a kit mixin with no twin in COVERS and no reason in EXEMPT");
            }
            if (covers.containsKey(mixin) && exempt.containsKey(mixin)) {
                problems.add(mixin + " is in both COVERS and EXEMPT");
            }
        }
        for (Map.Entry<String, List<String>> row : covers.entrySet()) {
            if (!listed.contains(row.getKey())) {
                problems.add(row.getKey() + " is in COVERS but no longer in the client list: drop its row");
            }
            if (row.getValue().isEmpty()) {
                problems.add(row.getKey() + " names no twin in COVERS");
            }
            for (String twin : row.getValue()) {
                if (!twins.contains(twin)) {
                    problems.add(row.getKey() + " is shown by " + twin + ", which is not a /vrphoto screen name");
                }
            }
        }
        for (Map.Entry<String, String> row : exempt.entrySet()) {
            if (!listed.contains(row.getKey())) {
                problems.add(row.getKey() + " is in EXEMPT but no longer in the client list: drop its row");
            }
            if (row.getValue().isBlank()) {
                problems.add(row.getKey() + " has no reason in EXEMPT");
            }
        }
        return problems;
    }

    @Test
    void everyTwinIsNamedVanillaAndClashesWithNoneOfOurs() {
        Set<String> own = DebugScreens.OWN.stream().map(DebugScreens.Entry::name).collect(Collectors.toSet());
        assertFalse(VanillaScreens.ENTRIES.isEmpty(), "no vanilla twins");
        for (DebugScreens.Entry entry : VanillaScreens.ENTRIES) {
            assertTrue(entry.name().startsWith("vanilla_"), entry.name() + " is a vanilla twin whose name does not start with vanilla_");
            assertFalse(own.contains(entry.name()), entry.name() + " is the name of one of our own screens too");
            assertTrue(DebugScreens.ENTRIES.contains(entry), entry.name() + " is a twin the command does not open");
        }
        for (DebugScreens.Entry entry : DebugScreens.OWN) {
            assertFalse(entry.name().startsWith("vanilla_"), entry.name() + " is one of our own screens named as a vanilla twin");
        }
    }

    /** The same scan as {@code DebugScreensTest}'s over {@code VanillaScreens.java}: a maker no entry uses would be a twin the list hides. */
    @Test
    void everyMethodThatMakesAScreenIsUsedByAnEntry() throws IOException {
        String source = Files.readString(root().resolve("src/main/java/com/voidreclaimer/client/debug/VanillaScreens.java"));
        Matcher list = Pattern.compile("ENTRIES = List\\.of\\((.*?)\\);\\s*\\n", Pattern.DOTALL).matcher(source);
        assertTrue(list.find(), "the scan could not find ENTRIES = List.of(...)");
        String entries = list.group(1);
        Matcher method = Pattern.compile("static [A-Za-z.]*Screen\\s+(\\w+)\\(").matcher(source);
        Set<String> makers = new TreeSet<>();
        Set<String> unused = new TreeSet<>();
        while (method.find()) {
            String name = method.group(1);
            makers.add(name);
            if (!Pattern.compile("::" + name + "\\b|\\b" + name + "\\s*\\(").matcher(entries).find()) {
                unused.add(name);
            }
        }
        assertTrue(makers.size() >= 5, "the scan found only " + makers + ", so it has stopped working");
        assertEquals(Set.of(), unused, "methods that make a screen no entry in VanillaScreens.ENTRIES uses");
    }

    @Test
    void theCraftersLayoutLeavesItsDisabledSlotsEmptyAndPowerIsItsOwnDataSlot() {
        for (int disabled : VanillaScreens.CRAFTER_DISABLED) {
            for (int filled : VanillaScreens.CRAFTER_FILLED) {
                assertFalse(disabled == filled, "slot " + disabled + " is disabled and filled: a disabled crafter slot holds nothing");
            }
            assertTrue(disabled >= 0 && disabled < 9, "slot " + disabled + " is not one of the crafter's nine");
        }
        assertEquals(9, VanillaScreens.CRAFTER_POWERED_DATA, "the crafter's powered flag follows its nine slot flags");
    }

    /**
     * The made-up trader shows every mark of the trade screen: more trades than the list's seven rows (so its thumb is live), each marked
     * trade a different one within the list, its discount leaving a price to pay, and its experience between its level's (an apprentice's
     * 10) and the next's (70), so the bar shows part full, with the first trade's experience to come still fitting on it.
     */
    @Test
    void theMadeUpTraderScrollsAndShowsEachMark() {
        assertTrue(VanillaScreens.MERCHANT_OFFERS > 7, "more trades than the seven rows, so the list scrolls");
        Set<Integer> marked = Set.of(VanillaScreens.MERCHANT_TWO_COSTS, VanillaScreens.MERCHANT_DISCOUNTED, VanillaScreens.MERCHANT_SOLD_OUT);
        assertEquals(3, marked.size(), "each mark on a trade of its own");
        for (int trade : marked) {
            assertTrue(trade > 0 && trade < 7, "trade " + trade + " shows without a scroll, and is not the first, which is chosen");
        }
        assertTrue(VanillaScreens.MERCHANT_DISCOUNT > 0 && VanillaScreens.MERCHANT_DISCOUNT < VanillaScreens.MERCHANT_DISCOUNT_PRICE,
                "the discount leaves a price to pay, so both counts show");
        assertEquals(2, VanillaScreens.MERCHANT_LEVEL, "an apprentice, whose level runs from 10 to 70 experience");
        assertTrue(VanillaScreens.MERCHANT_XP > 10 && VanillaScreens.MERCHANT_XP + VanillaScreens.MERCHANT_TRADE_XP < 70,
                "the bar part full, with the trade's experience to come on it too");
    }

    /**
     * The made-up donkey's chest is the widest a donkey or mule carries (five columns), and the made-up llama's a llama's real width for its
     * strength (1 to 5) and narrower, so the two twins show the chest pane at two widths.
     */
    @Test
    void theMadeUpChestsShowTwoWidths() {
        assertEquals(5, VanillaScreens.DONKEY_COLUMNS, "AbstractChestedHorse.getInventoryColumns: five while it carries a chest");
        assertTrue(VanillaScreens.LLAMA_COLUMNS >= 1 && VanillaScreens.LLAMA_COLUMNS < VanillaScreens.DONKEY_COLUMNS,
                "a llama's columns are its strength, 1 to 5, here narrower than the donkey's");
    }

    /** The made-up furnaces' data as {@code AbstractFurnaceMenu} reads it: the fuel's left over its whole, the cook's over its whole. */
    @Test
    void theMadeUpFurnacesBurnAt60PercentCookHalfwayAndIdleCold() {
        assertEquals(0.6f, VanillaScreens.FURNACE_BURNING[0] / (float) VanillaScreens.FURNACE_BURNING[1], 1e-6f, "the burning flame at 60%");
        assertEquals(0.5f, VanillaScreens.FURNACE_BURNING[2] / (float) VanillaScreens.FURNACE_BURNING[3], 1e-6f, "the arrow half full");
        assertEquals(VanillaScreens.FURNACE_DONE[3], VanillaScreens.FURNACE_DONE[2], "the done furnace's cook is at its end: the arrow full");
        assertEquals(VanillaScreens.FURNACE_DONE[1], VanillaScreens.FURNACE_DONE[0], "and its flame full");
        assertEquals(0, VanillaScreens.FURNACE_IDLE[0], "the idle furnace has no fuel burning (isLit reads the first slot)");
        assertEquals(0, VanillaScreens.FURNACE_IDLE[2], "and nothing cooking");
        for (int[] data : List.of(VanillaScreens.FURNACE_BURNING, VanillaScreens.FURNACE_DONE, VanillaScreens.FURNACE_IDLE)) {
            assertEquals(4, data.length, "a furnace menu has four data slots");
        }
    }

    /**
     * The made-up brewing stand's data as {@code BrewingStandScreen.renderBg} reads it: the arrow's 28 rows times what is done of the 400
     * ticks, and the fuel bar's 18 columns of the fuel's 20, rounded up as vanilla rounds them.
     */
    @Test
    void theMadeUpBrewingStandIsHalfwayWithHalfItsFuel() {
        int ticks = VanillaScreens.BREWING_HALF[0];
        int fuel = VanillaScreens.BREWING_HALF[1];
        assertEquals(2, VanillaScreens.BREWING_HALF.length, "a brewing stand menu has two data slots");
        assertEquals(14, (int) (28.0F * (1.0F - ticks / 400.0F)), "the arrow half full: 14 of its 28 rows");
        assertEquals(9, Math.clamp((18 * fuel + 20 - 1) / 20, 0, 18), "the trough half lit: 9 of its 18 columns");
    }

    /**
     * The made-up enchanting table's options as {@code EnchantmentScreen.renderBg} reads them for a survival player at the look's 20 levels: the
     * first two can be taken and the third is too dear, with lapis enough for all three so only levels stop it; each clue has its level.
     */
    @Test
    void theMadeUpEnchantingTableHasTwoOptionsInReachAndOneTooDear() {
        int levels = 20;
        assertEquals(3, VanillaScreens.ENCHANTING_COSTS.length, "three options");
        for (int option = 0; option < 3; option++) {
            boolean outOfReach = VanillaScreens.ENCHANTING_LAPIS < option + 1 || levels < VanillaScreens.ENCHANTING_COSTS[option];
            assertEquals(option == 2, outOfReach, "option " + (option + 1) + (option == 2 ? " is too dear" : " can be taken"));
            assertTrue(VanillaScreens.ENCHANTING_COSTS[option] > 0, "option " + (option + 1) + " has a cost, so its row shows");
            assertTrue(VanillaScreens.ENCHANTING_CLUE_LEVELS[option] >= 1, "and a clue level");
        }
        assertEquals(30, VanillaScreens.ENCHANTING_COSTS[2], "the third costs vanilla's highest");
    }

    /** The made-up beacons' levels as {@code BeaconScreen} reads them: a button is live while its tier is below the levels. */
    @Test
    void theMadeUpBeaconsAreFullAndOnOneLayer() {
        assertEquals(4, VanillaScreens.BEACON_FULL, "a full pyramid's four levels make every row live, the secondary's (tier 3) too");
        assertTrue(0 < VanillaScreens.BEACON_ONE_LAYER && 1 >= VanillaScreens.BEACON_ONE_LAYER,
                "one layer makes only the first primary row (tier 0) live");
    }

    /**
     * The twins over the player's real menu rather than a made-up one, whose clicks move real items: each says LIVE first in its about text,
     * so whoever lists the twins knows to look in a copy of the save (row n1203i-da-vkit-live-twins).
     */
    @Test
    void theLiveTwinsSaySoFirst() {
        for (String name : List.of("vanilla_inventory", "vanilla_creative")) {
            DebugScreens.Entry live = VanillaScreens.ENTRIES.stream().filter(entry -> entry.name().equals(name)).findFirst().orElseThrow();
            assertTrue(live.about().startsWith("LIVE: "), name + " acts on the real inventory, and its about text should say so first: "
                    + live.about());
            assertTrue(live.about().contains("copy of the save"), name + " should say where to look at it");
        }
    }

    /**
     * The creative twin opens only in creative, where vanilla's creative screen stays (outside it {@code init} swaps it for the survival
     * inventory), and its about text and its chat line say so; its states open the search tab, the survival inventory tab and ours.
     */
    @Test
    void theCreativeTwinSaysItIsCreativeOnlyAndOpensEachTab() {
        DebugScreens.Entry creative = VanillaScreens.ENTRIES.stream().filter(entry -> entry.name().equals("vanilla_creative")).findFirst()
                .orElseThrow();
        assertTrue(creative.about().contains("in creative only"), "the about text should say it opens only in creative: " + creative.about());
        assertTrue(VanillaScreens.CREATIVE_ONLY.startsWith("vanilla_creative opens only in creative"), VanillaScreens.CREATIVE_ONLY);
        assertTrue(VanillaScreens.CREATIVE_ONLY.contains("copy of the save"), "the chat line should say where to look too");
        assertEquals(List.of("search", "inventory", "ours"), creative.states().stream().map(DebugScreens.State::name).toList());
        assertEquals(Set.of("minecraft:building_blocks", "minecraft:search", "minecraft:inventory", "void_reclaimer:main"),
                Set.of(VanillaScreens.CREATIVE_ITEMS_TAB, VanillaScreens.CREATIVE_SEARCH_TAB, VanillaScreens.CREATIVE_INVENTORY_TAB,
                        VanillaScreens.CREATIVE_OUR_TAB), "the four tabs, by their registry ids");
    }

    /**
     * The made-up lectern's pages as {@code BookViewScreen.updateButtonVisibility} reads them: forward shows below the last page, back above
     * the first; so the first page shows only forward and the middle state both.
     */
    @Test
    void theMadeUpLecternShowsOneArrowThenBoth() {
        int last = VanillaScreens.LECTERN_PAGES - 1;
        assertTrue(VanillaScreens.LECTERN_FIRST == 0 && VanillaScreens.LECTERN_FIRST < last, "the first page: forward only");
        assertTrue(VanillaScreens.LECTERN_MIDDLE > 0 && VanillaScreens.LECTERN_MIDDLE < last, "the middle page: both arrows");
    }

    @Test
    void aMadeUpContainerShowsFullAndEmptyWellsSideBySide() {
        boolean full = false;
        boolean empty = false;
        for (int slot = 0; slot < 5; slot++) {
            full |= VanillaScreens.stocked(slot);
            empty |= !VanillaScreens.stocked(slot);
        }
        assertTrue(full && empty, "the hopper's five slots, the smallest made-up container, should show both a full and an empty well");
    }

    /** Every kit mixin in the client list has a twin that shows it, or a reason it has none; and no row outlives its mixin or its twin. */
    @Test
    void everyKitMixinHasATwinOrAReason() throws IOException {
        Set<String> listed = kitMixins(Files.readString(root().resolve("src/main/resources/void_reclaimer.mixins.json")));
        Set<String> twins = new TreeSet<>(DebugScreens.names());
        assertEquals(Set.of(), mappingProblems(listed, twins, COVERS, EXEMPT));
    }

    /** The mapping check itself, on made-up lists, so it is seen to catch each kind of slip while the real maps are still empty. */
    @Test
    void theMappingCheckCatchesAMissingRowAMissingTwinAndStaleRows() {
        Set<String> twins = Set.of("vanilla_chest");
        assertEquals(Set.of(), mappingProblems(Set.of("ChestKitMixin", "SlotKitMixin"), twins,
                Map.of("ChestKitMixin", List.of("vanilla_chest")), Map.of("SlotKitMixin", "a widget")));
        assertEquals(1, mappingProblems(Set.of("ChestKitMixin"), twins, Map.of(), Map.of()).size(), "a kit mixin in neither map");
        assertEquals(1, mappingProblems(Set.of("ChestKitMixin"), twins, Map.of("ChestKitMixin", List.of("vanilla_barrel")), Map.of()).size(),
                "a twin that is not a name");
        assertEquals(1, mappingProblems(Set.of(), twins, Map.of("ChestKitMixin", List.of("vanilla_chest")), Map.of()).size(), "a stale COVERS row");
        assertEquals(1, mappingProblems(Set.of(), twins, Map.of(), Map.of("SlotKitMixin", "a widget")).size(), "a stale EXEMPT row");
        assertEquals(Set.of("FooKitMixin"), kitMixins("{\"client\": [\"CameraPhotoMixin\", \"FooKitMixin\"], \"mixins\": [\"BarKitMixin\"]}"));
    }

    /**
     * A kit mixin never extends a Screen class: it uses the wrapped call's own arguments or casts to {@code AbstractContainerScreen}
     * ({@code docs/design/ui.md}), and {@code FrameCostCoveredTest} would read one that extends a screen as an untimed screen of ours.
     */
    @Test
    void noKitMixinExtendsAScreen() throws IOException {
        Pattern extendsScreen = Pattern.compile("class\\s+\\w+KitMixin\\b[^{]*\\bextends\\s+[\\w.]*Screen\\b");
        Set<String> offenders = new TreeSet<>();
        try (Stream<Path> files = Files.list(root().resolve("src/main/java/com/voidreclaimer/mixin"))) {
            for (Path file : files.filter(path -> path.getFileName().toString().endsWith("KitMixin.java")).toList()) {
                if (extendsScreen.matcher(Files.readString(file)).find()) {
                    offenders.add(file.getFileName().toString());
                }
            }
        }
        assertEquals(Set.of(), offenders, "kit mixins that extend a Screen class");
        assertTrue(extendsScreen.matcher("abstract class ChestKitMixin extends AbstractContainerScreen<ChestMenu> {").find(), "the scan has stopped working");
    }
}
