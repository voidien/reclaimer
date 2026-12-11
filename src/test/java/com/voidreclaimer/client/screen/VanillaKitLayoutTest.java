package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.client.screen.VanillaKitLayout.Rect;
import com.voidreclaimer.client.screen.VanillaKitLayout.SlotSpot;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Where kit 3 draws on a vanilla container screen: the panel and the wells ({@link VanillaKitLayout}). */
class VanillaKitLayoutTest {
    /** A chest screen's image width, and its height for {@code rows} rows ({@code ContainerScreen}: 114 + rows x 18). */
    private static final int CHEST_WIDTH = 176;

    private static int chestHeight(int rows) {
        return 114 + rows * 18;
    }

    /**
     * {@code ChestMenu}'s slots for {@code rows} rows, the numbers written in as vanilla places them: the chest's at 8 + col x 18,
     * 18 + row x 18; the player's three rows at 103 + row x 18 + (rows - 4) x 18; the hotbar at 161 + (rows - 4) x 18. Every slot full,
     * none locked.
     */
    private static List<SlotSpot> chest(int rows) {
        List<SlotSpot> slots = new ArrayList<>();
        int shift = (rows - 4) * 18;
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < 9; col++) {
                slots.add(new SlotSpot(8 + col * 18, 18 + row * 18, true, false, false, true));
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                slots.add(new SlotSpot(8 + col * 18, 103 + row * 18 + shift, true, true, false, true));
            }
        }
        for (int col = 0; col < 9; col++) {
            slots.add(new SlotSpot(8 + col * 18, 161 + shift, true, true, false, true));
        }
        return slots;
    }

    @Test
    void aLargeChestGetsAWellAtEverySlotOneOffItsItem() {
        List<SlotSpot> slots = chest(6);
        List<Rect> wells = VanillaKitLayout.wells(slots, CHEST_WIDTH, chestHeight(6));
        assertEquals(54 + 36, wells.size(), "a well for each of the chest's 54 slots and the player's 36");
        for (int i = 0; i < slots.size(); i++) {
            assertEquals(new Rect(slots.get(i).x() - 1, slots.get(i).y() - 1, 18, 18), wells.get(i), "slot " + i + "'s well");
        }
        assertEquals(new Rect(7, 17, 18, 18), wells.get(0), "the first chest slot's well");
        assertEquals(new Rect(151, 196, 18, 18), wells.get(89), "the last hotbar slot's well, at 161 + 36 - 1");
        assertEquals(90, new HashSet<>(wells).size(), "no two wells in one place");
    }

    @Test
    void aSevenRowChestStillGetsEveryWell() {
        assertEquals(63 + 36, VanillaKitLayout.wells(chest(7), CHEST_WIDTH, chestHeight(7)).size(), "a mod's 7-row chest");
        assertEquals(9 + 36, VanillaKitLayout.wells(chest(1), CHEST_WIDTH, chestHeight(1)).size(), "a mod's 1-row chest");
    }

    @Test
    void anInactiveOrOffscreenSlotGetsNoWell() {
        List<SlotSpot> slots = List.of(
                new SlotSpot(8, 18, false, false, false, true),
                new SlotSpot(-2000, -2000, true, false, false, false),
                new SlotSpot(8, 1000, true, false, false, false),
                new SlotSpot(177, 18, true, false, false, false),
                new SlotSpot(8, 36, true, false, false, false));
        assertEquals(List.of(new Rect(7, 35, 18, 18)), VanillaKitLayout.wells(slots, CHEST_WIDTH, chestHeight(3)),
                "only the active slot inside the image: not the inactive one, the creative wrapper at -2000, or two past the image's edges");
        assertEquals(1, VanillaKitLayout.wells(List.of(new SlotSpot(0, 0, true, false, false, false)), CHEST_WIDTH, chestHeight(3)).size(),
                "a slot at the image's corner, its well 1 px over the edge, still gets one");
    }

    @Test
    void anEmptyLockedInventorySlotShowsBarePanelAndAFullOneKeepsItsWell() {
        SlotSpot emptyLocked = new SlotSpot(8, 84, true, true, true, false);
        SlotSpot fullLocked = new SlotSpot(26, 84, true, true, true, true);
        SlotSpot emptyOpen = new SlotSpot(44, 84, true, true, false, false);
        assertEquals(List.of(new Rect(25, 83, 18, 18), new Rect(43, 83, 18, 18)),
                VanillaKitLayout.wells(List.of(emptyLocked, fullLocked, emptyOpen), CHEST_WIDTH, chestHeight(3)),
                "the empty locked slot has no well; the locked one with items (give-only) and the open empty one do");
    }

    @Test
    void aChestSlotIsNeverLockedWhateverTheBody() {
        // A chest slot at container index 20, which on a drone's body would be a locked inventory place: it is the chest's, so never.
        SlotSpot chestSlot = new SlotSpot(8 + 2 * 18, 18 + 2 * 18, true, false, true, false);
        assertFalse(VanillaKitLayout.locked(chestSlot), "a chest's own slot is never one of the body's locked places");
        assertEquals(1, VanillaKitLayout.wells(List.of(chestSlot), CHEST_WIDTH, chestHeight(3)).size(), "so its empty well shows");
        assertTrue(VanillaKitLayout.locked(new SlotSpot(8, 84, true, true, true, false)), "the player's own locked slot is");
    }

    @Test
    void aLockedInventorySlotThatStillHoldsItemsIsVeiledAsInTheBodysInventory() {
        assertTrue(VanillaKitLayout.veiled(true, true, true), "a locked slot of the player's inventory with items is give-only: veiled");
        assertFalse(VanillaKitLayout.veiled(true, true, false), "an empty locked slot is bare panel, no veil");
        assertFalse(VanillaKitLayout.veiled(true, false, true), "an open slot with items is not veiled");
        assertFalse(VanillaKitLayout.veiled(true, false, false), "an open empty slot is not veiled");
    }

    @Test
    void aChestSlotIsNeverVeiledWhateverTheBody() {
        // A chest slot at container index 20 holding items, which on a drone's body would be a locked inventory place: it is the chest's.
        assertFalse(VanillaKitLayout.veiled(false, true, true), "a chest's own slot with items is never veiled");
        assertFalse(VanillaKitLayout.veiled(false, false, true), "nor an open chest slot");
    }

    @Test
    void theDarkSquareIsOnlyOnAScreenWithItsOwnArtAndTheVeilOnlyOnAKittedOne() {
        assertTrue(VanillaKitLayout.darkensLockedSlots(false, false), "a mod's own grey art keeps the dark square over locked slots");
        assertFalse(VanillaKitLayout.darkensLockedSlots(false, true), "a kitted vanilla screen shows bare panel, no dark square");
        assertFalse(VanillaKitLayout.darkensLockedSlots(true, false), "the body's inventory draws its own locked slots");
        assertTrue(VanillaKitLayout.veilsLockedSlots(false, true), "a kitted vanilla screen veils give-only slots");
        assertFalse(VanillaKitLayout.veilsLockedSlots(false, false), "a screen with its own art gets no veil, only the dark square");
        assertFalse(VanillaKitLayout.veilsLockedSlots(true, false), "the body's inventory veils its own, so not twice");
        assertFalse(VanillaKitLayout.veilsLockedSlots(true, true), "nor twice were it ever kitted");
    }

    @Test
    void thePanelIsTheImageItselfSoAClickOnItsRimIsNotOutside() {
        for (int rows = 1; rows <= 6; rows++) {
            assertEquals(new Rect(0, 0, CHEST_WIDTH, chestHeight(rows)), VanillaKitLayout.panelRect(CHEST_WIDTH, chestHeight(rows)),
                    rows + " rows: the panel is vanilla's image rect, which hasClickedOutside and JEI read");
        }
    }

    /**
     * A menu's own slots at {@code x0 + col x 18, y0 + row x 18} for {@code rows} x {@code cols}, then the player's three rows at
     * {@code inventoryY} and the hotbar 58 under them, as vanilla's storage menus place them. Every slot full, none locked.
     */
    private static List<SlotSpot> storage(int x0, int y0, int rows, int cols, int inventoryY) {
        List<SlotSpot> slots = new ArrayList<>();
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                slots.add(new SlotSpot(x0 + col * 18, y0 + row * 18, true, false, false, true));
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                slots.add(new SlotSpot(8 + col * 18, inventoryY + row * 18, true, true, false, true));
            }
        }
        for (int col = 0; col < 9; col++) {
            slots.add(new SlotSpot(8 + col * 18, inventoryY + 58, true, true, false, true));
        }
        return slots;
    }

    /** Every slot gets its well one off its item, wholly inside the image: none cut off at the panel's foot or its sides. */
    private static void everyWellInside(String screen, List<SlotSpot> slots, int width, int height) {
        List<Rect> wells = VanillaKitLayout.wells(slots, width, height);
        assertEquals(slots.size(), wells.size(), screen + ": a well for every slot");
        for (int i = 0; i < slots.size(); i++) {
            Rect well = wells.get(i);
            assertEquals(new Rect(slots.get(i).x() - 1, slots.get(i).y() - 1, 18, 18), well, screen + ": slot " + i + "'s well");
            assertTrue(well.x() >= 0 && well.y() >= 0 && well.x() + well.width() <= width && well.y() + well.height() <= height,
                    screen + ": slot " + i + "'s well " + well + " runs past the " + width + " x " + height + " image");
        }
    }

    @Test
    void theHoppersShortImageKeepsEveryWellInside() {
        // HopperMenu: five slots at 44 + col x 18, 20; the player's rows at 51 + row x 18, the hotbar at 109. HopperScreen: 133 tall.
        List<SlotSpot> hopper = storage(44, 20, 1, 5, 51);
        everyWellInside("the hopper", hopper, CHEST_WIDTH, 133);
        assertEquals(new Rect(7, 108, 18, 18), VanillaKitLayout.wells(hopper, CHEST_WIDTH, 133).get(5 + 27),
                "the first hotbar well, 7 px clear of the hopper's 133 px foot");
    }

    @Test
    void theShulkerBoxsTallerImageKeepsEveryWellInside() {
        // ShulkerBoxMenu: 27 slots at 8 + col x 18, 18 + row x 18; the player's rows at 84, the hotbar at 142. ShulkerBoxScreen: 167 tall.
        everyWellInside("the shulker box", storage(8, 18, 3, 9, 84), CHEST_WIDTH, 167);
    }

    @Test
    void theDispensersGridKeepsEveryWellInside() {
        // DispenserMenu (the dropper's too): nine slots at 62 + col x 18, 17 + row x 18; the player's rows at 84. DispenserScreen: 166 tall.
        everyWellInside("the dispenser", storage(62, 17, 3, 3, 84), CHEST_WIDTH, 166);
    }

    /**
     * Every colour a later kit PR maps a vanilla label to, or keeps (each PR adds its own: enchanting, anvil, merchant, effects), so the
     * funnel never changes a colour a screen chose for the kit: the beacon's 0xE0E0E0, the anvil's green cost 0x80FF20 and its "Too
     * Expensive!" 0xFF6060, the item count's white, and kit 3's own text colours.
     */
    private static final List<Integer> MAPPED = List.of(0xE0E0E0, 0x80FF20, 0xFF6060, 0xFFFFFF, Kit.TEXT, Kit.DIM, Kit.ACCENT, Kit.OK);

    @Test
    void vanillasGreyLabelsBecomeKitText() {
        assertEquals(Kit.TEXT, VanillaKitLayout.labelColour(0x404040), "vanilla's title and \"Inventory\" grey");
        assertEquals(Kit.TEXT, VanillaKitLayout.labelColour(0xFF404040), "the same grey with full alpha");
        assertTrue(Contrast.ratio(0x404040, Kit.HUD_GROUND) < Contrast.READABLE, "vanilla's grey would not read on the panel");
    }

    @Test
    void aColourThatReadsIsKept() {
        for (int colour : MAPPED) {
            assertEquals(colour, VanillaKitLayout.labelColour(colour), Integer.toHexString(colour) + " passes the funnel unchanged");
            assertTrue(Contrast.ratio(colour, Kit.HUD_GROUND) >= Contrast.READABLE, Integer.toHexString(colour) + " reads on the panel");
        }
    }

    @Test
    void aModsDarkLabelIsLiftedUntilItReads() {
        int lifted = VanillaKitLayout.labelColour(0x303030);
        assertTrue(lifted != 0x303030, "a mod's own dark grey is changed");
        assertTrue(Contrast.ratio(lifted, Kit.HUD_GROUND) >= Contrast.READABLE, "and reads on the panel: " + Integer.toHexString(lifted));
        assertEquals(0, lifted >>> 24, "its alpha (none, which the font draws opaque) is kept");
    }

    /**
     * The lectern's page text (row n1203i-da-vkit-lectern): vanilla's black, which would not read on the panel, becomes kit 3's text colour,
     * which does; any other colour passed is kept.
     */
    @Test
    void theLecternsPageTextIsKitTextAndReads() {
        assertEquals(Kit.TEXT, VanillaKitLayout.bookText(0), "vanilla's black (0, drawn opaque)");
        assertEquals(Kit.TEXT, VanillaKitLayout.bookText(0xFF000000), "the same black with full alpha");
        assertTrue(Contrast.ratio(0x000000, Kit.HUD_GROUND) < Contrast.READABLE, "vanilla's black would not read on the panel");
        assertTrue(Contrast.ratio(Kit.TEXT, Kit.HUD_GROUND) >= Contrast.READABLE, "Kit.TEXT reads on the panel");
        assertEquals(0xFF8BE8F7, VanillaKitLayout.bookText(0xFF8BE8F7), "a colour a mod passed is kept");
    }

    /**
     * A written book's own coloured words on a kitted lectern (known issue vkit-lectern-book-colours): a dark one (dark blue, dark grey,
     * black) is lifted until it reads on the panel; one that already reads keeps its colour.
     */
    @Test
    void theBooksOwnDarkWordsAreLiftedUntilTheyRead() {
        for (int dark : new int[] {0x0000AA, 0x555555, 0x000000, 0xAA0000}) {
            int lifted = VanillaKitLayout.bookWord(dark);
            assertTrue(Contrast.ratio(dark, Kit.HUD_GROUND) < Contrast.READABLE, "the word would not read: " + Integer.toHexString(dark));
            assertTrue(Contrast.ratio(lifted, Kit.HUD_GROUND) >= Contrast.READABLE, "lifted, it reads: " + Integer.toHexString(lifted));
            assertEquals(0, lifted >>> 24, "an RGB style colour, no alpha");
        }
        assertEquals(0x55FFFF, VanillaKitLayout.bookWord(0x55FFFF), "aqua already reads and is kept");
        assertEquals(0xFFFF55, VanillaKitLayout.bookWord(0xFFFF55), "yellow already reads and is kept");
    }

    /** The page arrows: vanilla's four sprites, each its way and lit or not; any other id keeps its art. */
    @Test
    void eachPageSpriteIsItsArrow() {
        assertEquals(new VanillaKitLayout.PageArrow(true, false), VanillaKitLayout.pageArrow("minecraft:widget/page_forward"));
        assertEquals(new VanillaKitLayout.PageArrow(true, true), VanillaKitLayout.pageArrow("minecraft:widget/page_forward_highlighted"));
        assertEquals(new VanillaKitLayout.PageArrow(false, false), VanillaKitLayout.pageArrow("minecraft:widget/page_backward"));
        assertEquals(new VanillaKitLayout.PageArrow(false, true), VanillaKitLayout.pageArrow("minecraft:widget/page_backward_highlighted"));
        assertEquals(null, VanillaKitLayout.pageArrow("somemod:widget/page_forward"), "a mod's sprite keeps its art");
    }

    /** The switch (the owner's q1): only a container screen, and only while {@code hud.kitVanillaScreens} is on, is the kit's to draw. */
    @Test
    void theSwitchDecidesWhetherTheKitClaimsAScreen() {
        assertTrue(VanillaKitLayout.claims(true, true));
        assertFalse(VanillaKitLayout.claims(true, false), "with the switch off every vanilla screen keeps its own art");
        assertFalse(VanillaKitLayout.claims(false, true), "a screen that is not a container screen is never the kit's");
    }

    /** {@code /vrclient vanillakit}'s reasons: drawn, the switch off, a foreign texture declined, and no wrap ran at all. */
    @Test
    void eachVerdictGivesItsOwnReason() {
        assertEquals(VanillaKitLayout.RESTYLED, VanillaKitLayout.verdictWhy(true, false, true, true));
        assertEquals(VanillaKitLayout.SWITCH_OFF, VanillaKitLayout.verdictWhy(false, false, true, false));
        assertEquals(VanillaKitLayout.OWN_TEXTURE, VanillaKitLayout.verdictWhy(false, true, true, true));
        assertEquals(VanillaKitLayout.OWN_BACKGROUND, VanillaKitLayout.verdictWhy(false, false, false, true));
        // No wrap asked (Create's screen, ours): its class draws its own background, the switch on or off.
        assertEquals(VanillaKitLayout.OWN_BACKGROUND, VanillaKitLayout.verdictWhy(false, false, false, false));
        assertEquals(4, new HashSet<>(List.of(VanillaKitLayout.RESTYLED, VanillaKitLayout.SWITCH_OFF, VanillaKitLayout.OWN_TEXTURE,
                VanillaKitLayout.OWN_BACKGROUND)).size(), "four reasons, each its own line");
        assertTrue(VanillaKitLayout.SWITCH_OFF.contains("hud.kitVanillaScreens"), "the switch's reason names the config key to turn it on");
    }

    /** A verdict is written when it changes, not every frame; the newest comes first, each class once, at most 16. */
    @Test
    void verdictsAreKeptNewestFirstOncePerClassAndCapped() {
        List<VanillaKitLayout.Verdict> kept = new ArrayList<>();
        assertTrue(VanillaKitLayout.remember(kept, "a.Chest", true, VanillaKitLayout.RESTYLED));
        assertFalse(VanillaKitLayout.remember(kept, "a.Chest", true, VanillaKitLayout.RESTYLED), "the same frame again writes nothing");
        assertTrue(VanillaKitLayout.remember(kept, "b.Create", false, VanillaKitLayout.OWN_BACKGROUND));
        assertTrue(VanillaKitLayout.remember(kept, "a.Chest", false, VanillaKitLayout.SWITCH_OFF), "a changed verdict is written");
        assertEquals(2, kept.size(), "each class once");
        assertEquals(new VanillaKitLayout.Verdict("a.Chest", false, VanillaKitLayout.SWITCH_OFF), kept.get(0), "the newest first");
        for (int i = 0; i < 30; i++) {
            VanillaKitLayout.remember(kept, "c.Screen" + i, false, VanillaKitLayout.OWN_BACKGROUND);
        }
        assertEquals(VanillaKitLayout.VERDICTS_KEPT, kept.size());
        assertEquals("c.Screen29", kept.get(0).screenClass());
        assertEquals("c.Screen14", kept.get(kept.size() - 1).screenClass(), "the oldest are dropped");
    }

    /** {@code /vrclient vanillakit}'s lines: the switch, the open screen's verdict, then every class kept. */
    @Test
    void theCheckSaysTheSwitchTheOpenScreenAndEachClass() {
        List<VanillaKitLayout.Verdict> kept = List.of(
                new VanillaKitLayout.Verdict("net.minecraft.client.gui.screens.inventory.ContainerScreen", true, VanillaKitLayout.RESTYLED),
                new VanillaKitLayout.Verdict("com.simibubi.create.Some$Screen", false, VanillaKitLayout.OWN_BACKGROUND));
        List<String> lines = VanillaKitLayout.checkLines(true, "net.minecraft.client.gui.screens.inventory.ContainerScreen", true, kept, false);
        assertEquals("Kit look on vanilla screens: on (client config hud.kitVanillaScreens).", lines.get(0));
        assertEquals("Open screen: ContainerScreen, restyled.", lines.get(1));
        assertEquals("- ContainerScreen: restyled", lines.get(3));
        assertEquals("- Some$Screen: " + VanillaKitLayout.OWN_BACKGROUND, lines.get(4));
        List<String> full = VanillaKitLayout.checkLines(false, "x.ChatScreen", false, kept, true);
        assertTrue(full.get(0).contains("off"));
        assertEquals("Open screen: x.ChatScreen, not a container screen, so the kit never draws it.", full.get(1));
        assertEquals("- com.simibubi.create.Some$Screen: " + VanillaKitLayout.OWN_BACKGROUND, full.get(4), "the log gets full names");
        assertEquals(List.of("Kit look on vanilla screens: on (client config hud.kitVanillaScreens).", "Open screen: none.",
                "No container screen seen in this world yet."), VanillaKitLayout.checkLines(true, null, false, List.of(), false));
        assertEquals("Open screen: New, not drawn yet.", VanillaKitLayout.checkLines(true, "a.New", true, kept, false).get(1));
    }

    @Test
    void aFurnaceScreenThatPassesItsOwnTextureKeepsItsArt() {
        for (String vanilla : VanillaKitLayout.FURNACE_TEXTURES) {
            assertFalse(VanillaKitLayout.ownTexture(vanilla, VanillaKitLayout.FURNACE_TEXTURES), vanilla + " is vanilla's own and is restyled");
        }
        assertEquals(3, VanillaKitLayout.FURNACE_TEXTURES.size(), "the furnace, the blast furnace and the smoker");
        String foreign = "somemod:textures/gui/container/alloy_furnace.png";
        boolean declined = VanillaKitLayout.ownTexture(foreign, VanillaKitLayout.FURNACE_TEXTURES);
        assertTrue(declined, "a mod's own furnace texture is not vanilla's");
        assertEquals(VanillaKitLayout.OWN_TEXTURE, VanillaKitLayout.verdictWhy(false, declined, false, true),
                "a screen that passes its own texture is left alone and /vrclient vanillakit says it keeps its art");
        assertTrue(VanillaKitLayout.ownTexture("somemod:container/alloy_furnace/lit_progress", VanillaKitLayout.FURNACE_FLAMES),
                "a mod's own flame sprite is drawn as it is");
        assertFalse(VanillaKitLayout.ownTexture("minecraft:container/smoker/burn_progress", VanillaKitLayout.FURNACE_ARROWS),
                "the smoker's arrow is vanilla's and gives way to the kit's");
    }

    /**
     * Each id the furnace wraps take for vanilla's is one of vanilla's own files (the client's resources are on the test classpath), so a
     * slip in an id would not leave vanilla's furnace in its own art while the kit looks for a texture no screen passes.
     */
    @Test
    void theFurnaceIdsAreVanillasOwnFiles() {
        for (String texture : VanillaKitLayout.FURNACE_TEXTURES) {
            String path = "assets/minecraft/" + texture.substring("minecraft:".length());
            assertTrue(texture.startsWith("minecraft:") && getClass().getClassLoader().getResource(path) != null, texture + " is not one of vanilla's files");
        }
        for (String sprite : java.util.stream.Stream.concat(VanillaKitLayout.FURNACE_FLAMES.stream(), VanillaKitLayout.FURNACE_ARROWS.stream()).toList()) {
            String path = "assets/minecraft/textures/gui/sprites/" + sprite.substring("minecraft:".length()) + ".png";
            assertTrue(sprite.startsWith("minecraft:") && getClass().getClassLoader().getResource(path) != null, sprite + " is not one of vanilla's sprites");
        }
        assertEquals(3, VanillaKitLayout.FURNACE_FLAMES.size(), "a flame for each of the three");
        assertEquals(3, VanillaKitLayout.FURNACE_ARROWS.size(), "an arrow for each of the three");
    }

    @Test
    void theBrewingIdsAreVanillasOwnFiles() {
        for (String texture : VanillaKitLayout.BREWING_TEXTURES) {
            String path = "assets/minecraft/" + texture.substring("minecraft:".length());
            assertTrue(texture.startsWith("minecraft:") && getClass().getClassLoader().getResource(path) != null, texture + " is not one of vanilla's files");
        }
        for (java.util.Set<String> sprites : List.of(VanillaKitLayout.BREWING_FUEL, VanillaKitLayout.BREWING_PROGRESS, VanillaKitLayout.BREWING_BUBBLES)) {
            assertEquals(1, sprites.size(), "one sprite each");
            for (String sprite : sprites) {
                String path = "assets/minecraft/textures/gui/sprites/" + sprite.substring("minecraft:".length()) + ".png";
                assertTrue(sprite.startsWith("minecraft:") && getClass().getClassLoader().getResource(path) != null, sprite + " is not one of vanilla's sprites");
            }
        }
        assertFalse(VanillaKitLayout.ownTexture("minecraft:textures/gui/container/brewing_stand.png", VanillaKitLayout.BREWING_TEXTURES),
                "vanilla's brewing stand texture is restyled");
        assertTrue(VanillaKitLayout.ownTexture("somemod:textures/gui/still.png", VanillaKitLayout.BREWING_TEXTURES), "another texture keeps its art");
    }

    /**
     * The enchanting table's options read on the kit (row n1203i-da-vkit-enchanting): every colour vanilla works out for them is mapped to a
     * kit colour that reads on a kit row and on the panel's inset at {@link Contrast#READABLE} (vanilla's own do not: its glyph browns and its
     * dark cost green were drawn on parchment), and that the label funnel would pass unchanged; any other colour (a mod's) is kept.
     */
    @Test
    void theEnchantingOptionsReadOnTheKit() {
        List<Integer> vanillas = List.of(VanillaKitLayout.ENCHANTING_GLYPHS, VanillaKitLayout.ENCHANTING_GLYPHS_OFF,
                VanillaKitLayout.ENCHANTING_GLYPHS_LIT, VanillaKitLayout.ENCHANTING_COST, VanillaKitLayout.ENCHANTING_COST_OFF);
        assertEquals(List.of(0x685E4A, 0x342F25, 0xFFFF80, 0x80FF20, 0x407F10), vanillas, "vanilla's five, as EnchantmentScreen.renderBg works them out");
        for (int vanilla : vanillas) {
            int kit = VanillaKitLayout.enchantingColour(vanilla);
            String name = Integer.toHexString(vanilla) + " as " + Integer.toHexString(kit);
            assertTrue(Contrast.ratio(kit, Kit.ROW) >= Contrast.READABLE, name + " reads on a kit row");
            assertTrue(Contrast.ratio(kit, Kit.INSET) >= Contrast.READABLE, name + " reads on the inset");
            assertTrue(Contrast.ratio(kit, Kit.HUD_GROUND) >= Contrast.READABLE, name + " reads on an inactive row");
            assertEquals(kit, VanillaKitLayout.labelColour(kit), name + " passes the label funnel unchanged");
            assertTrue(MAPPED.contains(kit), name + " is in the funnel's list of kept colours");
        }
        assertEquals(Kit.DIM, VanillaKitLayout.enchantingColour(VanillaKitLayout.ENCHANTING_COST_OFF), "a cost the player cannot pay is dim");
        assertEquals(Kit.OK, VanillaKitLayout.enchantingColour(VanillaKitLayout.ENCHANTING_COST), "one they can pay is the status green");
        assertEquals(Kit.ACCENT, VanillaKitLayout.enchantingColour(VanillaKitLayout.ENCHANTING_GLYPHS_LIT), "the glyphs under the mouse are the accent");
        assertEquals(Kit.DIM, VanillaKitLayout.enchantingColour(VanillaKitLayout.ENCHANTING_GLYPHS), "the glyphs at rest are dim");
        assertEquals(Kit.DIM, VanillaKitLayout.enchantingColour(VanillaKitLayout.ENCHANTING_GLYPHS_OFF), "and so are those of an option out of reach");
        for (int other : List.of(0x123456, 0xFF6060, 0xFFFFFF, 0x404040)) {
            assertEquals(other, VanillaKitLayout.enchantingColour(other), Integer.toHexString(other) + " is not one of the table's: kept");
        }
    }

    /** Each enchanting sprite the wrap takes for vanilla's is one of vanilla's own files, and gives way to the row or chip it should. */
    @Test
    void theEnchantingIdsAreVanillasOwnFilesAndGiveWayToTheirRowOrChip() {
        for (String texture : VanillaKitLayout.ENCHANTING_TEXTURES) {
            String path = "assets/minecraft/" + texture.substring("minecraft:".length());
            assertTrue(texture.startsWith("minecraft:") && getClass().getClassLoader().getResource(path) != null, texture + " is not one of vanilla's files");
        }
        List<String> sprites = new ArrayList<>(List.of(VanillaKitLayout.ENCHANTING_ROW, VanillaKitLayout.ENCHANTING_ROW_LIT, VanillaKitLayout.ENCHANTING_ROW_OFF));
        sprites.addAll(VanillaKitLayout.ENCHANTING_LEVELS);
        sprites.addAll(VanillaKitLayout.ENCHANTING_LEVELS_OFF);
        for (String sprite : sprites) {
            String path = "assets/minecraft/textures/gui/sprites/" + sprite.substring("minecraft:".length()) + ".png";
            assertTrue(sprite.startsWith("minecraft:") && getClass().getClassLoader().getResource(path) != null, sprite + " is not one of vanilla's sprites");
        }
        assertEquals(ThinLook.REST, VanillaKitLayout.enchantingRow(VanillaKitLayout.ENCHANTING_ROW), "an option at rest");
        assertEquals(ThinLook.LIT, VanillaKitLayout.enchantingRow(VanillaKitLayout.ENCHANTING_ROW_LIT), "an option under the mouse");
        assertEquals(ThinLook.INACTIVE, VanillaKitLayout.enchantingRow(VanillaKitLayout.ENCHANTING_ROW_OFF), "an option out of reach");
        for (int level = 1; level <= 3; level++) {
            assertEquals(level, VanillaKitLayout.enchantingPips(VanillaKitLayout.ENCHANTING_LEVELS.get(level - 1)), "level " + level + "'s pips");
            assertEquals(level, VanillaKitLayout.enchantingPips(VanillaKitLayout.ENCHANTING_LEVELS_OFF.get(level - 1)), "level " + level + "'s pips, out of reach");
            assertEquals(null, VanillaKitLayout.enchantingRow(VanillaKitLayout.ENCHANTING_LEVELS.get(level - 1)), "a level mark is no row");
        }
        for (String row : List.of(VanillaKitLayout.ENCHANTING_ROW, VanillaKitLayout.ENCHANTING_ROW_LIT, VanillaKitLayout.ENCHANTING_ROW_OFF)) {
            assertEquals(0, VanillaKitLayout.enchantingPips(row), "a row is no level mark");
        }
        assertEquals(null, VanillaKitLayout.enchantingRow("somemod:container/table/row"), "another mod's row keeps its art");
        assertEquals(0, VanillaKitLayout.enchantingPips("somemod:container/table/level_1"), "and so does its level mark");
        assertFalse(VanillaKitLayout.ownTexture("minecraft:textures/gui/container/enchanting_table.png", VanillaKitLayout.ENCHANTING_TEXTURES),
                "vanilla's enchanting table texture is restyled");
        assertTrue(VanillaKitLayout.ownTexture("somemod:textures/gui/altar.png", VanillaKitLayout.ENCHANTING_TEXTURES), "another texture keeps its art");
    }

    /**
     * The beacon's ids are vanilla's own files, and each button sprite maps to the kit look of the state vanilla picks it for
     * ({@code BeaconScreenButton.renderWidget}: not active, then selected, then hovered or focused), the order {@link ThinLook#of} keeps.
     */
    @Test
    void theBeaconIdsAreVanillasOwnFilesAndEachButtonSpriteHasItsStatesLook() {
        for (String texture : VanillaKitLayout.BEACON_TEXTURES) {
            String path = "assets/minecraft/" + texture.substring("minecraft:".length());
            assertTrue(texture.startsWith("minecraft:") && getClass().getClassLoader().getResource(path) != null, texture + " is not one of vanilla's files");
        }
        java.util.Map<String, ThinLook> buttons = java.util.Map.of(
                "minecraft:container/beacon/button_disabled", ThinLook.of(false, false, false),
                "minecraft:container/beacon/button_selected", ThinLook.of(true, true, false),
                "minecraft:container/beacon/button_highlighted", ThinLook.of(true, false, true),
                "minecraft:container/beacon/button", ThinLook.of(true, false, false));
        List<String> sprites = new ArrayList<>(buttons.keySet());
        sprites.add(VanillaKitLayout.BEACON_CONFIRM);
        sprites.add(VanillaKitLayout.BEACON_CANCEL);
        for (String sprite : sprites) {
            String path = "assets/minecraft/textures/gui/sprites/" + sprite.substring("minecraft:".length()) + ".png";
            assertTrue(sprite.startsWith("minecraft:") && getClass().getClassLoader().getResource(path) != null, sprite + " is not one of vanilla's sprites");
        }
        buttons.forEach((sprite, look) -> assertEquals(look, VanillaKitLayout.beaconLook(sprite), sprite + "'s look"));
        assertEquals(4, new HashSet<>(buttons.values()).size(), "four different looks for the four states");
        assertEquals(null, VanillaKitLayout.beaconLook("somemod:container/beacon/button"), "another mod's sprite keeps its art");
        assertEquals(null, VanillaKitLayout.beaconLook(VanillaKitLayout.BEACON_CONFIRM), "an icon sprite is not a button face");
        assertFalse(VanillaKitLayout.ownTexture("minecraft:textures/gui/container/beacon.png", VanillaKitLayout.BEACON_TEXTURES), "vanilla's beacon is restyled");
    }

    /**
     * The anvil's cost line keeps vanilla's colours on the kit's panel (row n1203i-da-vkit-anvil): "Too Expensive!" and a cost the player
     * cannot pay in 0xFF6060, a cost they can in 0x80FF20 ({@code AnvilScreen.renderLabels}); both pass the label funnel unchanged and read
     * on {@link Kit#HUD_GROUND}. The first plan's {@link Kit#CRITICAL} would not have read there.
     */
    @Test
    void theAnvilsTooExpensiveRedStaysVanillasAndReads() {
        int tooExpensive = 16736352;
        int affordable = 8453920;
        assertEquals(0xFF6060, tooExpensive, "AnvilScreen's red, as it writes it");
        for (int colour : List.of(tooExpensive, affordable)) {
            assertEquals(colour, VanillaKitLayout.labelColour(colour), Integer.toHexString(colour) + " passes the funnel unchanged");
            assertTrue(Contrast.ratio(colour, Kit.HUD_GROUND) >= Contrast.READABLE, Integer.toHexString(colour) + " reads on the panel");
        }
        assertTrue(Contrast.ratio(Kit.CRITICAL, Kit.HUD_GROUND) < Contrast.READABLE, "the kit's CRITICAL would not read as a label there");
    }

    /**
     * The anvil's and the smithing table's ids are vanilla's own files, a mod's own texture on {@code ItemCombinerScreen} keeps its art,
     * and the rename field's two sprites map to the typing look and to the dim-edged off look.
     */
    @Test
    void theAnvilAndSmithingIdsAreVanillasOwnFilesAndTheFieldHasALookForEachSprite() {
        for (String texture : VanillaKitLayout.COMBINER_TEXTURES) {
            String path = "assets/minecraft/" + texture.substring("minecraft:".length());
            assertTrue(texture.startsWith("minecraft:") && getClass().getClassLoader().getResource(path) != null, texture + " is not one of vanilla's files");
            assertFalse(VanillaKitLayout.ownTexture(texture, VanillaKitLayout.COMBINER_TEXTURES), texture + " is restyled");
        }
        List<String> sprites = new ArrayList<>(VanillaKitLayout.COMBINER_ERRORS);
        sprites.add(VanillaKitLayout.ANVIL_FIELD);
        sprites.add(VanillaKitLayout.ANVIL_FIELD_OFF);
        for (String sprite : sprites) {
            String path = "assets/minecraft/textures/gui/sprites/" + sprite.substring("minecraft:".length()) + ".png";
            assertTrue(sprite.startsWith("minecraft:") && getClass().getClassLoader().getResource(path) != null, sprite + " is not one of vanilla's sprites");
        }
        assertEquals(2, VanillaKitLayout.COMBINER_ERRORS.size(), "the anvil's error and the smithing table's");
        assertTrue(VanillaKitLayout.ownTexture("somemod:textures/gui/container/press.png", VanillaKitLayout.COMBINER_TEXTURES),
                "a mod's own texture on ItemCombinerScreen keeps its art");
        assertEquals(ThinLook.TYPING, VanillaKitLayout.fieldLook(VanillaKitLayout.ANVIL_FIELD), "a name can be typed: the typing look");
        ThinLook off = VanillaKitLayout.fieldLook(VanillaKitLayout.ANVIL_FIELD_OFF);
        assertEquals(VanillaKitLayout.FIELD_OFF, off, "nothing to rename: the off look");
        assertEquals(Kit.DIM, off.edge(), "the off field is edged in DIM");
        assertTrue(off.edge() != ThinLook.TYPING.edge() && off.fill() == ThinLook.TYPING.fill(), "the two differ by their edge only");
        assertTrue(Contrast.ratio(off.edge(), Kit.HUD_GROUND) >= Contrast.READABLE, "the off field's edge still shows where the name goes");
        assertEquals(null, VanillaKitLayout.fieldLook("somemod:container/anvil/text_field"), "another mod's field sprite keeps its art");
    }

    /**
     * The trade screen (row n1203i-da-vkit-merchant): its labels' grey ({@code MerchantScreen.renderLabels}: 4210752, the title, "Trades"
     * and "Inventory") becomes {@link Kit#TEXT}; {@link Kit#CRITICAL} is the colour of its three marks of a trade that cannot be had, or not
     * at its old price (a sold-out row's arrow, the cross over the big arrow, the stroke through a discounted price), and never of text: no
     * colour passes the label funnel as it, and it would not read as a label on the panel. Its ids are vanilla's own files, each restyled,
     * and a mod's keep their art.
     */
    @Test
    void theTradeScreensLabelsReadAndItsRedIsForMarksOnly() {
        assertEquals(0x404040, 4210752, "MerchantScreen's label grey, as it writes it");
        assertEquals(Kit.TEXT, VanillaKitLayout.labelColour(4210752), "the trade screen's labels become kit text");
        for (int colour : List.of(4210752, 0xFF404040, 0x303030, 0x000000, 0xFF0000, Kit.CRITICAL, Kit.CRITICAL & 0xFFFFFF)) {
            assertTrue(VanillaKitLayout.labelColour(colour) != Kit.CRITICAL, Integer.toHexString(colour) + " never becomes CRITICAL text");
        }
        assertTrue(Contrast.ratio(Kit.CRITICAL, Kit.HUD_GROUND) < Contrast.READABLE, "CRITICAL would not read as text on the panel");
        List<String> red = List.of(VanillaKitLayout.MERCHANT_TRADE_ARROW_OUT, VanillaKitLayout.MERCHANT_OUT_OF_STOCK, VanillaKitLayout.MERCHANT_DISCOUNT);
        for (String sprite : VanillaKitLayout.MERCHANT_SPRITES) {
            String path = "assets/minecraft/textures/gui/sprites/" + sprite.substring("minecraft:".length()) + ".png";
            assertTrue(sprite.startsWith("minecraft:") && getClass().getClassLoader().getResource(path) != null, sprite + " is not one of vanilla's sprites");
            boolean thumb = VanillaKitLayout.thumbLive(sprite) >= 0;
            int colour = VanillaKitLayout.merchantColour(sprite);
            assertTrue(thumb != (colour != 0), sprite + " is drawn either as the thumb or in a colour of its own");
            assertEquals(red.contains(sprite), colour == Kit.CRITICAL, sprite + (red.contains(sprite) ? " is a refusal: CRITICAL" : " is not a refusal"));
        }
        assertEquals(Kit.OUTLINE, VanillaKitLayout.merchantColour(VanillaKitLayout.MERCHANT_XP_BACKGROUND), "the level bar's track");
        assertEquals(Kit.OK, VanillaKitLayout.merchantColour(VanillaKitLayout.MERCHANT_XP_CURRENT), "the level so far");
        assertEquals(VanillaKitLayout.XP_TO_COME, VanillaKitLayout.merchantColour(VanillaKitLayout.MERCHANT_XP_RESULT), "the level the trade adds");
        assertTrue(Contrast.ratio(VanillaKitLayout.XP_TO_COME, Kit.OUTLINE) > 1.5 && Contrast.ratio(Kit.OK, VanillaKitLayout.XP_TO_COME) > 1.5,
                "the part to come reads apart from the track and from the level so far");
        assertEquals(1, VanillaKitLayout.thumbLive(VanillaKitLayout.MERCHANT_SCROLLER));
        assertEquals(0, VanillaKitLayout.thumbLive(VanillaKitLayout.MERCHANT_SCROLLER_OFF));
        assertEquals(0, VanillaKitLayout.merchantColour("somemod:container/villager/trade_arrow"), "a mod's sprite keeps its art");
        String texture = VanillaKitLayout.MERCHANT_TEXTURES.iterator().next();
        assertTrue(getClass().getClassLoader().getResource("assets/minecraft/" + texture.substring("minecraft:".length())) != null, texture);
        assertFalse(VanillaKitLayout.ownTexture(texture, VanillaKitLayout.MERCHANT_TEXTURES), "vanilla's trade texture is restyled");
        assertTrue(VanillaKitLayout.ownTexture("somemod:textures/gui/container/trader.png", VanillaKitLayout.MERCHANT_TEXTURES),
                "a mod's own texture keeps its art");
    }

    /**
     * {@code HorseInventoryMenu}'s slots as vanilla places them: the saddle at 8, 18 (shown while {@code isSaddleable}), the armour or carpet
     * at 8, 36 (shown while {@code canUseSlot(BODY)}), the chest's 3 rows of {@code columns} from 80, 18, then the player's 36 from 8, 84.
     * The saddle and armour slots hold what {@code saddled} says; every other slot is full.
     */
    static List<SlotSpot> horseSlots(boolean saddle, boolean armour, int columns, boolean saddled) {
        List<SlotSpot> slots = new ArrayList<>();
        slots.add(new SlotSpot(8, 18, saddle, false, false, saddled));
        slots.add(new SlotSpot(8, 36, armour, false, false, saddled));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < columns; col++) {
                slots.add(new SlotSpot(80 + col * 18, 18 + row * 18, true, false, false, true));
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                slots.add(new SlotSpot(8 + col * 18, 84 + row * 18, true, true, false, true));
            }
        }
        for (int col = 0; col < 9; col++) {
            slots.add(new SlotSpot(8 + col * 18, 142, true, true, false, true));
        }
        return slots;
    }

    /**
     * The horse screen's wells follow {@code Slot.isActive} (row n1203i-da-vkit-horse): a horse shows the saddle's and the armour's wells, a
     * donkey or mule the saddle's only, a llama the carpet's only (a llama is never saddleable), and the chest's wells only while it carries
     * one, so no well stands where the animal has no slot.
     */
    @Test
    void theHorseScreensWellsFollowIsActive() {
        Rect saddle = new Rect(7, 17, 18, 18);
        Rect armour = new Rect(7, 35, 18, 18);
        List<Rect> horse = VanillaKitLayout.wells(horseSlots(true, true, 0, false), 176, 166);
        assertTrue(horse.contains(saddle) && horse.contains(armour), "a horse shows its saddle and armour wells");
        assertEquals(38, horse.size(), "a horse: the saddle, the armour and the player's 36");
        List<Rect> donkey = VanillaKitLayout.wells(horseSlots(true, false, 5, false), 176, 166);
        assertTrue(donkey.contains(saddle) && !donkey.contains(armour), "a donkey shows its saddle well and no armour well");
        assertEquals(1 + 15 + 36, donkey.size(), "a donkey with a chest: the saddle, five columns of three and the player's 36");
        List<Rect> llama = VanillaKitLayout.wells(horseSlots(false, true, 3, false), 176, 166);
        assertFalse(llama.contains(saddle), "no saddle well on a llama");
        assertTrue(llama.contains(armour), "a llama shows its carpet well");
        assertEquals(1 + 9 + 36, llama.size(), "a llama of strength 3 with a chest: the carpet, three columns of three and the player's 36");
        for (Rect well : llama) {
            assertTrue(well.x() >= 0 && well.y() >= 0 && well.x() + well.width() <= 176 && well.y() + well.height() <= 166, well + " lies in the image");
        }
    }

    /**
     * A horse screen hint stands only on a shown slot's empty well: over the empty saddle well, not once the saddle is in, not where a
     * llama has no saddle slot (bare panel), and not where no slot stands.
     */
    @Test
    void aHorseHintStandsOnlyOnAShownEmptyWell() {
        assertTrue(VanillaKitLayout.emptyWellAt(horseSlots(true, true, 0, false), 7, 17), "the horse's empty saddle well takes its hint");
        assertTrue(VanillaKitLayout.emptyWellAt(horseSlots(true, true, 0, false), 7, 35), "the horse's empty armour well takes its hint");
        assertFalse(VanillaKitLayout.emptyWellAt(horseSlots(true, true, 0, true), 7, 17), "a saddle in its slot hides the hint");
        assertFalse(VanillaKitLayout.emptyWellAt(horseSlots(false, true, 3, false), 7, 17), "no hint where a llama has no saddle slot");
        assertFalse(VanillaKitLayout.emptyWellAt(horseSlots(true, true, 0, false), 30, 30), "no hint where no slot stands");
    }

    /** The horse screen's texture and slot sprites are vanilla's own files, each restyled; a mod's keep their art. */
    @Test
    void theHorseScreensIdsAreVanillasAndAModsKeepTheirArt() {
        String texture = VanillaKitLayout.HORSE_TEXTURES.iterator().next();
        assertTrue(getClass().getClassLoader().getResource("assets/minecraft/" + texture.substring("minecraft:".length())) != null, texture);
        assertFalse(VanillaKitLayout.ownTexture(texture, VanillaKitLayout.HORSE_TEXTURES), "vanilla's horse texture is restyled");
        assertTrue(VanillaKitLayout.ownTexture("somemod:textures/gui/container/camel.png", VanillaKitLayout.HORSE_TEXTURES), "a mod's keeps its art");
        List<String> sprites = new ArrayList<>(VanillaKitLayout.HORSE_HINTS);
        sprites.add(VanillaKitLayout.HORSE_CHEST_SLOTS);
        for (String sprite : sprites) {
            String path = "assets/minecraft/textures/gui/sprites/" + sprite.substring("minecraft:".length()) + ".png";
            assertTrue(sprite.startsWith("minecraft:") && getClass().getClassLoader().getResource(path) != null, sprite + " is not one of vanilla's sprites");
        }
        assertEquals(3, VanillaKitLayout.HORSE_HINTS.size(), "the saddle's, the armour's and the carpet's");
    }

    /**
     * The effect column's names and times are drawn in {@link Kit#TEXT} and {@link Kit#DIM} ({@code EffectColumnKitMixin}); were the label
     * funnel ever on round them, it would pass both unchanged, so the name stays brighter than the time.
     */
    @Test
    void theEffectColumnsColoursPassTheFunnelUnchanged() {
        assertEquals(Kit.TEXT, VanillaKitLayout.labelColour(Kit.TEXT), "the effect's name");
        assertEquals(Kit.DIM, VanillaKitLayout.labelColour(Kit.DIM), "the effect's time left");
        assertTrue(Contrast.ratio(Kit.DIM, Kit.HUD_GROUND) >= Contrast.READABLE, "the time left reads on the effect box's face");
    }
}
