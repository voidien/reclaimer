package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.client.screen.VanillaKitLayout.Rect;
import com.voidreclaimer.client.screen.VanillaKitLayout.SlotSpot;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Kit 3's marks on vanilla's screens ({@link VanillaMarkShapes}), first the crafting table's. */
class VanillaMarkShapesTest {
    /** {@code CraftingScreen}'s image. */
    private static final Rect CRAFTING_IMAGE = new Rect(0, 0, 176, 166);
    /** JEI's "Show all recipes" area on the crafting table's screen, in the image (JEI 19's vanilla plugin: 88, 32, 28 x 23). */
    private static final Rect JEI_CRAFTING_AREA = new Rect(88, 32, 28, 23);
    /** {@code CraftingMenu}'s result slot item, as vanilla places it. */
    private static final int RESULT_X = 124;
    private static final int RESULT_Y = 35;
    /** What the recipe book tints for a ghost result: 4 px round the result's item ({@code GhostRecipe.render}: x - 4 to x + 20). */
    private static final Rect GHOST_RESULT = new Rect(RESULT_X - 4, RESULT_Y - 4, 24, 24);

    /** {@code CraftingMenu}'s slots as vanilla places them: the result, the 3 x 3 grid at 30 + col x 18, 17 + row x 18, the player's 36. */
    private static List<SlotSpot> craftingSlots() {
        List<SlotSpot> slots = new ArrayList<>();
        slots.add(new SlotSpot(RESULT_X, RESULT_Y, true, false, false, true));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                slots.add(new SlotSpot(30 + col * 18, 17 + row * 18, true, false, false, true));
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

    private static List<Rect> craftingWells() {
        return VanillaKitLayout.wells(craftingSlots(), CRAFTING_IMAGE.width(), CRAFTING_IMAGE.height());
    }

    /** Every pixel a list of rectangles fills, as x * 1000 + y. */
    private static Set<Integer> pixels(List<Rect> rects) {
        Set<Integer> pixels = new HashSet<>();
        for (Rect rect : rects) {
            for (int x = rect.x(); x < rect.x() + rect.width(); x++) {
                for (int y = rect.y(); y < rect.y() + rect.height(); y++) {
                    assertTrue(pixels.add(x * 1000 + y), "the mark's rectangles overlap at " + x + ", " + y + ": a fill with alpha would draw darker there");
                }
            }
        }
        return pixels;
    }

    @Test
    void everyCraftingMarkLiesInsideTheImage() {
        Rect well = VanillaMarkShapes.resultWell(RESULT_X, RESULT_Y);
        assertTrue(VanillaMarkShapes.within(well, CRAFTING_IMAGE), "the result well should lie inside the crafting table's 176 x 166 image");
        for (Rect part : VanillaMarkShapes.arrowRight(VanillaMarkShapes.CRAFTING_ARROW)) {
            assertTrue(VanillaMarkShapes.within(part, CRAFTING_IMAGE), "the arrow's " + part + " should lie inside the image");
        }
    }

    @Test
    void theCraftingArrowStaysInsideJeisShowRecipesArea() {
        assertTrue(VanillaMarkShapes.within(VanillaMarkShapes.CRAFTING_ARROW, JEI_CRAFTING_AREA),
                "the arrow should lie inside JEI's crafting click area (88, 32, 28 x 23), so a hover over it still says \"Show all recipes\"");
        for (Rect part : VanillaMarkShapes.arrowRight(VanillaMarkShapes.CRAFTING_ARROW)) {
            assertTrue(VanillaMarkShapes.within(part, VanillaMarkShapes.CRAFTING_ARROW), "every part of the arrow should keep to its box: " + part);
        }
    }

    @Test
    void theResultWellHoldsTheGhostResultExactly() {
        Rect well = VanillaMarkShapes.resultWell(RESULT_X, RESULT_Y);
        assertEquals(new Rect(119, 30, 26, 26), well, "a 26 px result well 5 px out from the result's item");
        assertEquals(GHOST_RESULT, VanillaMarkShapes.inside(well), "the well's dark inside should be the 24 px the ghost result tints, so the tint fills it");
    }

    @Test
    void theResultWellsRingAndEdgeMeetTheSlotsOwnWellWithNoGapOrOverlap() {
        Rect well = VanillaMarkShapes.resultWell(RESULT_X, RESULT_Y);
        Set<Integer> ring = pixels(VanillaMarkShapes.ring(well));
        Set<Integer> edge = pixels(VanillaMarkShapes.edge(well));
        Set<Integer> item = pixels(List.of(new Rect(RESULT_X, RESULT_Y, VanillaMarkShapes.ITEM, VanillaMarkShapes.ITEM)));
        Set<Integer> whole = pixels(List.of(well));
        Set<Integer> covered = new HashSet<>(ring);
        assertTrue(java.util.Collections.disjoint(ring, edge), "the ring and the edge should not overlap");
        assertTrue(java.util.Collections.disjoint(ring, item), "the ring should leave the 16 px middle to the slot's own dark well");
        assertTrue(java.util.Collections.disjoint(edge, item), "the edge should not reach the slot's middle");
        covered.addAll(edge);
        covered.addAll(item);
        assertEquals(whole, covered, "the ring, the edge and the slot's own dark middle should fill the 26 px well with no gap");
    }

    @Test
    void noCraftingMarkOverlapsASlotsWell() {
        List<Rect> wells = craftingWells();
        assertEquals(46, wells.size(), "the crafting table shows 46 wells: the result, the grid's 9 and the player's 36");
        assertTrue(VanillaMarkShapes.clear(VanillaMarkShapes.CRAFTING_ARROW, wells), "the arrow should overlap no slot's well");
        Rect resultsOwn = new Rect(RESULT_X - 1, RESULT_Y - 1, VanillaKitLayout.WELL, VanillaKitLayout.WELL);
        Rect resultWell = VanillaMarkShapes.resultWell(RESULT_X, RESULT_Y);
        for (Rect well : wells) {
            if (!well.equals(resultsOwn)) {
                assertFalse(VanillaMarkShapes.overlaps(resultWell, well), "the result well should overlap no other slot's well, but meets " + well);
            }
        }
        assertFalse(VanillaMarkShapes.clear(VanillaMarkShapes.CRAFTING_ARROW, List.of(new Rect(100, 40, 18, 18))),
                "a mod's slot where the arrow stands should keep the arrow from drawing");
    }

    @Test
    void theArrowPointsRightWithItsTipOnTheMiddleRow() {
        List<Rect> parts = VanillaMarkShapes.arrowRight(0, 0, 22, 15);
        Set<Integer> filled = pixels(parts);
        assertTrue(filled.contains(0 * 1000 + 7), "the shaft should start at the box's left on its middle row");
        int tipX = parts.stream().mapToInt(part -> part.x() + part.width()).max().orElseThrow() - 1;
        Rect tip = parts.get(parts.size() - 1);
        assertEquals(new Rect(tipX, 7, 1, 1), tip, "the head should narrow to one pixel on the middle row at its right");
        assertTrue(filled.contains(14 * 1000) && filled.contains(14 * 1000 + 14), "the head's back should span the box's whole height");
    }

    /** {@code CrafterScreen}'s image, the same size as the crafting table's. */
    private static final Rect CRAFTER_IMAGE = new Rect(0, 0, 176, 166);
    /** {@code CrafterMenu}'s result slot item ({@code NonInteractiveResultSlot} at 134, 35), last in its menu. */
    private static final int CRAFTER_RESULT_X = 134;
    private static final int CRAFTER_RESULT_Y = 35;
    /** The crafter's disabled slots in these tests, by menu index, as the {@code vanilla_crafter} twin disables them. */
    private static final Set<Integer> CRAFTER_OFF = Set.of(1, 5);

    /** {@code CrafterMenu}'s slots as vanilla places them: the 3 x 3 grid at 26 + col x 18, 17 + row x 18, the player's 36, the result. */
    private static List<SlotSpot> crafterSlots() {
        List<SlotSpot> slots = new ArrayList<>();
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                slots.add(new SlotSpot(26 + col * 18, 17 + row * 18, true, false, false, false));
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
        slots.add(new SlotSpot(CRAFTER_RESULT_X, CRAFTER_RESULT_Y, true, false, false, true));
        return slots;
    }

    @Test
    void aDisabledCrafterSlotIsBarePanelUnderItsCross() {
        List<SlotSpot> slots = crafterSlots();
        List<SlotSpot> shown = VanillaMarkShapes.switchedOff(slots, CRAFTER_OFF::contains);
        assertEquals(slots.size(), shown.size(), "switching slots off keeps the list's size and order");
        List<Rect> wells = VanillaKitLayout.wells(shown, CRAFTER_IMAGE.width(), CRAFTER_IMAGE.height());
        assertEquals(46 - CRAFTER_OFF.size(), wells.size(), "the crafter shows a well at every slot but its two disabled ones");
        for (int index = 0; index < slots.size(); index++) {
            SlotSpot slot = slots.get(index);
            Rect own = new Rect(slot.x() - 1, slot.y() - 1, VanillaKitLayout.WELL, VanillaKitLayout.WELL);
            assertEquals(!CRAFTER_OFF.contains(index), wells.contains(own),
                    "slot " + index + (CRAFTER_OFF.contains(index) ? " is disabled and should be bare panel" : " should keep its well"));
        }
        for (int index = 0; index < 9; index++) {
            SlotSpot slot = slots.get(index);
            Rect item = new Rect(slot.x(), slot.y(), VanillaMarkShapes.ITEM, VanillaMarkShapes.ITEM);
            Rect inset = new Rect(slot.x() + 1, slot.y() + 1, VanillaMarkShapes.ITEM - 2, VanillaMarkShapes.ITEM - 2);
            List<Rect> cross = VanillaMarkShapes.slotOff(slot.x(), slot.y());
            Set<Integer> filled = pixels(cross);
            assertEquals(20, filled.size(), "the cross is two 10 px diagonals that share no pixel");
            for (Rect part : cross) {
                assertTrue(VanillaMarkShapes.within(part, inset), "slot " + index + "'s cross should keep inside its 16 px well area, clear of its edge: " + part);
                assertTrue(VanillaMarkShapes.within(part, item), "slot " + index + "'s cross should lie inside its 16 px item: " + part);
            }
            int left = slot.x() + VanillaMarkShapes.CROSS_INSET;
            int top = slot.y() + VanillaMarkShapes.CROSS_INSET;
            assertTrue(filled.contains(left * 1000 + top) && filled.contains((left + 9) * 1000 + top + 9)
                    && filled.contains((left + 9) * 1000 + top) && filled.contains(left * 1000 + top + 9),
                    "the cross should reach all four corners of its 10 px box, so it reads as an X");
        }
    }

    @Test
    void theCraftersSignalPipKeepsToVanillasSpotOffEveryWell() {
        Rect signal = VanillaMarkShapes.CRAFTER_SIGNAL;
        assertEquals(new Rect(97, 35, 16, 16), signal, "vanilla's redstone mark: the screen's middle plus 9, less 48, is 97, 35 of the image");
        assertTrue(VanillaMarkShapes.within(signal, CRAFTER_IMAGE), "the signal's box should lie inside the crafter's image");
        List<Rect> wells = new ArrayList<>(VanillaKitLayout.wells(crafterSlots(), CRAFTER_IMAGE.width(), CRAFTER_IMAGE.height()));
        Rect result = VanillaMarkShapes.resultWell(CRAFTER_RESULT_X, CRAFTER_RESULT_Y);
        assertEquals(new Rect(129, 30, 26, 26), result, "the crafter's result well stands where vanilla's result frame does");
        assertTrue(VanillaMarkShapes.within(result, CRAFTER_IMAGE), "the result well should lie inside the image");
        wells.add(result);
        assertTrue(VanillaMarkShapes.clear(signal, wells), "the signal's box should overlap no slot's well and not the result well");
        Set<Integer> pip = pixels(VanillaMarkShapes.signalPip(signal.x(), signal.y()));
        Set<Integer> ring = pixels(VanillaMarkShapes.signalRing(signal.x(), signal.y()));
        for (Rect part : VanillaMarkShapes.signalPip(signal.x(), signal.y())) {
            assertTrue(VanillaMarkShapes.within(part, signal), "the pip should keep to its 16 px box: " + part);
        }
        assertEquals(VanillaMarkShapes.PIP * VanillaMarkShapes.PIP - 4, pip.size(), "the pip is a 10 px square less its four corner pixels");
        assertTrue(pip.containsAll(ring), "the unpowered outline should be the pip's own edge, inside its shape");
        assertEquals(4 * (VanillaMarkShapes.PIP - 2), ring.size(), "the outline is 1 px all round, its cut corners open");
        assertFalse(ring.contains((signal.x() + 8) * 1000 + signal.y() + 8), "the outline should leave the pip's middle open, so off reads apart from on");
    }

    /** {@code AbstractFurnaceScreen}'s image, the same for the furnace, the blast furnace and the smoker. */
    private static final Rect FURNACE_IMAGE = new Rect(0, 0, 176, 166);
    /** JEI's "Show all recipes" area on the furnaces' screens, in the image (JEI 19's vanilla plugin: 78, 32, 28 x 23). */
    private static final Rect JEI_FURNACE_AREA = new Rect(78, 32, 28, 23);
    /** Vanilla's lit sprite's 14 x 14 box, where {@code renderBg} draws the flame. */
    private static final Rect VANILLA_FLAME = new Rect(56, 36, 14, 14);
    /** {@code AbstractFurnaceMenu}'s result slot item ({@code FurnaceResultSlot} at 116, 35). */
    private static final int FURNACE_RESULT_X = 116;
    private static final int FURNACE_RESULT_Y = 35;

    /** {@code AbstractFurnaceMenu}'s slots as vanilla places them: the input, the fuel, the result, then the player's 36. */
    private static List<SlotSpot> furnaceSlots() {
        List<SlotSpot> slots = new ArrayList<>();
        slots.add(new SlotSpot(56, 17, true, false, false, true));
        slots.add(new SlotSpot(56, 53, true, false, false, true));
        slots.add(new SlotSpot(FURNACE_RESULT_X, FURNACE_RESULT_Y, true, false, false, true));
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

    @Test
    void theFlameKeepsToVanillasFlameBoxAndTheArrowToItsSpriteAndJeisArea() {
        Rect flame = VanillaMarkShapes.FURNACE_FLAME;
        assertEquals(VANILLA_FLAME, flame, "the kit's flame stands in vanilla's lit sprite box");
        for (Rect part : VanillaMarkShapes.flame(flame.x(), flame.y())) {
            assertTrue(VanillaMarkShapes.within(part, VANILLA_FLAME), "the flame's " + part + " should lie inside (56, 36) 14 x 14");
        }
        Rect arrow = VanillaMarkShapes.FURNACE_ARROW;
        assertTrue(VanillaMarkShapes.within(arrow, VanillaMarkShapes.FURNACE_BURN_SPRITE), "the arrow should lie inside vanilla's sprite box (79, 34) 24 x 16");
        assertTrue(VanillaMarkShapes.within(arrow, JEI_FURNACE_AREA),
                "the arrow should lie inside JEI's furnace click area (78, 32, 28 x 23), so a hover over it still says \"Show all recipes\"");
        for (Rect part : VanillaMarkShapes.arrowRight(arrow)) {
            assertTrue(VanillaMarkShapes.within(part, arrow), "every part of the arrow should keep to its box: " + part);
        }
        assertTrue(VanillaMarkShapes.within(flame, FURNACE_IMAGE) && VanillaMarkShapes.within(arrow, FURNACE_IMAGE), "both marks lie inside the image");
    }

    @Test
    void theArrowFollowsTheSpriteBoxItIsGiven() {
        Rect sprite = VanillaMarkShapes.FURNACE_BURN_SPRITE;
        assertEquals(VanillaMarkShapes.FURNACE_ARROW, VanillaMarkShapes.furnaceArrowAt(sprite.x(), sprite.y()), "at vanilla's own box the arrow is the image's");
        Rect moved = VanillaMarkShapes.furnaceArrowAt(sprite.x() + 309, sprite.y() + 97);
        assertEquals(new Rect(VanillaMarkShapes.FURNACE_ARROW.x() + 309, VanillaMarkShapes.FURNACE_ARROW.y() + 97, 24, 15), moved,
                "with the screen moved (the recipe book's 77 px), the arrow moves by as much");
    }

    @Test
    void theFlameIsWholeAndLitFromTheBottomUp() {
        Rect box = VanillaMarkShapes.FURNACE_FLAME;
        Set<Integer> whole = pixels(VanillaMarkShapes.flame(box.x(), box.y()));
        assertEquals(Set.of(), pixels(VanillaMarkShapes.flameLit(box.x(), box.y(), 0, 14)), "a cold furnace lights none of the flame");
        assertEquals(whole, pixels(VanillaMarkShapes.flameLit(box.x(), box.y(), 14, 14)), "a full fuel lights the whole flame");
        for (int lit = 1; lit <= 14; lit++) {
            Set<Integer> shown = pixels(VanillaMarkShapes.flameLit(box.x(), box.y(), lit, 14));
            assertTrue(whole.containsAll(shown), "the lit flame keeps to the flame's shape at " + lit);
            int top = box.y() + 14 - lit;
            for (int pixel : whole) {
                assertEquals(pixel % 1000 >= top, shown.contains(pixel), "at " + lit + " of 14 the flame is lit from row " + top + " down, and only there: "
                        + pixel / 1000 + ", " + pixel % 1000);
            }
        }
        assertFalse(pixels(VanillaMarkShapes.flameLit(box.x(), box.y(), 1, 14)).isEmpty(), "vanilla's least lit height, 1, still shows the flame's foot");
    }

    @Test
    void theArrowFillsFromTheLeftAndTheFullFillReachesItsTip() {
        Rect arrow = VanillaMarkShapes.FURNACE_ARROW;
        Set<Integer> whole = pixels(VanillaMarkShapes.arrowRight(arrow));
        assertTrue(VanillaMarkShapes.arrowFill(arrow, 0, 24).isEmpty(), "a furnace that is not cooking has no fill rect, only the empty arrow");
        List<Rect> full = VanillaMarkShapes.arrowFill(arrow, 24, 24);
        assertEquals(whole, pixels(full), "the full fill is the whole arrow");
        int tip = arrow.x() + arrow.width() - 1;
        int middle = arrow.y() + arrow.height() / 2;
        assertTrue(pixels(full).contains(tip * 1000 + middle), "the full fill reaches the arrow's tip, " + tip + ", " + middle);
        for (int filled = 1; filled < 24; filled++) {
            Set<Integer> shown = pixels(VanillaMarkShapes.arrowFill(arrow, filled, 24));
            assertFalse(shown.isEmpty(), "a cook just begun (" + filled + " of 24) shows some fill");
            for (int pixel : whole) {
                assertEquals(pixel / 1000 < arrow.x() + filled, shown.contains(pixel),
                        "at " + filled + " of 24 the arrow is filled up to column " + (arrow.x() + filled) + " and no further: " + pixel / 1000 + ", " + pixel % 1000);
            }
        }
    }

    @Test
    void noFurnaceMarkOverlapsASlotsWell() {
        List<Rect> wells = new ArrayList<>(VanillaKitLayout.wells(furnaceSlots(), FURNACE_IMAGE.width(), FURNACE_IMAGE.height()));
        assertEquals(39, wells.size(), "the furnace shows 39 wells: the input, the fuel, the result and the player's 36");
        Rect result = VanillaMarkShapes.resultWell(FURNACE_RESULT_X, FURNACE_RESULT_Y);
        assertEquals(new Rect(111, 30, 26, 26), result, "the furnace's result well stands where vanilla's result frame does");
        assertTrue(VanillaMarkShapes.within(result, FURNACE_IMAGE), "the result well should lie inside the image");
        wells.add(result);
        assertTrue(VanillaMarkShapes.clear(VanillaMarkShapes.FURNACE_FLAME, wells), "the flame should overlap no slot's well and not the result well");
        assertTrue(VanillaMarkShapes.clear(VanillaMarkShapes.FURNACE_ARROW, wells), "the arrow should overlap no slot's well and not the result well");
    }

    /** {@code BrewingStandScreen}'s image. */
    private static final Rect BREWING_IMAGE = new Rect(0, 0, 176, 166);
    /** JEI's "Show all recipes" area on the brewing stand's screen, in the image (JEI 19's vanilla plugin: 97, 16, 14 x 30). */
    private static final Rect JEI_BREWING_AREA = new Rect(97, 16, 14, 30);
    /** The wells of {@code BrewingStandMenu}'s own slots, each at its item's x - 1, y - 1. */
    private static final Rect LEFT_BOTTLE = new Rect(55, 50, 18, 18);
    private static final Rect MIDDLE_BOTTLE = new Rect(78, 57, 18, 18);
    private static final Rect RIGHT_BOTTLE = new Rect(101, 50, 18, 18);
    private static final Rect INGREDIENT = new Rect(78, 16, 18, 18);
    private static final Rect FUEL = new Rect(16, 16, 18, 18);

    /** {@code BrewingStandMenu}'s slots as vanilla places them: the three bottles, the ingredient, the blaze powder, then the player's 36. */
    private static List<SlotSpot> brewingSlots() {
        List<SlotSpot> slots = new ArrayList<>();
        for (Rect well : List.of(LEFT_BOTTLE, MIDDLE_BOTTLE, RIGHT_BOTTLE, INGREDIENT, FUEL)) {
            slots.add(new SlotSpot(well.x() + 1, well.y() + 1, true, false, false, false));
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

    private static List<Rect> brewingWells() {
        return VanillaKitLayout.wells(brewingSlots(), BREWING_IMAGE.width(), BREWING_IMAGE.height());
    }

    @Test
    void eachBrewingTubeEndsOnItsWellsEdgeAndOverlapsNoWell() {
        List<Rect> wells = brewingWells();
        assertEquals(41, wells.size(), "the brewing stand shows 41 wells: three bottles, the ingredient, the fuel and the player's 36");
        assertTrue(wells.containsAll(List.of(LEFT_BOTTLE, MIDDLE_BOTTLE, RIGHT_BOTTLE, INGREDIENT, FUEL)), "the stand's own wells stand where its slots are");
        Rect trunk = VanillaMarkShapes.BREWING_TRUNK;
        assertTrue(VanillaMarkShapes.abut(trunk, INGREDIENT), "the trunk should start on the ingredient's well's bottom edge");
        assertTrue(VanillaMarkShapes.abut(trunk, MIDDLE_BOTTLE), "the trunk should end on the middle bottle's well's top edge");
        assertTrue(VanillaMarkShapes.abut(VanillaMarkShapes.BREWING_LEFT_ARM, LEFT_BOTTLE), "the left arm should end on the left bottle's well's edge");
        assertTrue(VanillaMarkShapes.abut(VanillaMarkShapes.BREWING_LEFT_ARM, trunk), "the left arm should leave the trunk");
        assertTrue(VanillaMarkShapes.abut(VanillaMarkShapes.BREWING_RIGHT_ARM, RIGHT_BOTTLE), "the right arm should end on the right bottle's well's edge");
        assertTrue(VanillaMarkShapes.abut(VanillaMarkShapes.BREWING_RIGHT_ARM, trunk), "the right arm should leave the trunk");
        for (Rect tube : VanillaMarkShapes.brewingTubes()) {
            assertTrue(VanillaMarkShapes.clear(tube, wells), "the tube " + tube + " should overlap no well");
            assertTrue(VanillaMarkShapes.within(tube, BREWING_IMAGE), "the tube " + tube + " should lie inside the image");
        }
        pixels(VanillaMarkShapes.brewingTubes());
    }

    @Test
    void theFuelPipeRunsUnbrokenFromTheBlazeWellToTheTrough() {
        List<Rect> pipe = VanillaMarkShapes.BREWING_FUEL_PIPE;
        assertTrue(VanillaMarkShapes.abut(pipe.get(0), FUEL), "the pipe should leave the blaze powder's well on its edge");
        Rect troughLeft = VanillaMarkShapes.troughEdge().get(2);
        assertTrue(VanillaMarkShapes.abut(pipe.get(pipe.size() - 1), troughLeft), "the pipe should end on the trough's left edge");
        for (int index = 1; index < pipe.size(); index++) {
            assertTrue(VanillaMarkShapes.abut(pipe.get(index - 1), pipe.get(index)), "the pipe should run unbroken: " + pipe.get(index - 1) + " to " + pipe.get(index));
        }
        assertTrue(VanillaMarkShapes.clearAll(pipe, brewingWells()), "the pipe and coil should overlap no well");
        pixels(pipe);
    }

    @Test
    void theTroughAndTheBubbleColumnStandInVanillasPlacesClearOfTheWells() {
        List<Rect> wells = brewingWells();
        assertEquals(new Rect(60, 44, 18, 4), VanillaMarkShapes.BREWING_TROUGH, "the trough is vanilla's fuel sprite box");
        assertEquals(new Rect(63, 14, 12, 29), VanillaMarkShapes.BREWING_BUBBLES, "the bubbles keep to vanilla's sprite box");
        assertTrue(VanillaMarkShapes.clearAll(VanillaMarkShapes.troughEdge(), wells), "the trough's edge should overlap no well");
        assertTrue(VanillaMarkShapes.clearAll(VanillaMarkShapes.bubbleGlass(), wells), "the bubble column's glass should overlap no well");
        Rect troughTop = VanillaMarkShapes.troughEdge().get(0);
        for (Rect wall : VanillaMarkShapes.bubbleGlass()) {
            assertTrue(VanillaMarkShapes.abut(wall, troughTop), "the column's wall " + wall + " should stand on the trough's edge");
            assertFalse(VanillaMarkShapes.overlaps(wall, VanillaMarkShapes.BREWING_BUBBLES), "the glass stands outside the bubbles' box");
            assertTrue(wall.y() >= 6 + 9 + 1, "the glass keeps a row clear of the title's line (titleLabelY 6, the font's 9 px line): " + wall);
        }
        Set<Integer> track = pixels(List.of(VanillaMarkShapes.BREWING_TROUGH));
        assertTrue(VanillaMarkShapes.troughFill(60, 44, 0, 18).isEmpty(), "no fuel lights none of the trough");
        assertEquals(track, pixels(VanillaMarkShapes.troughFill(60, 44, 18, 18)), "full fuel lights the whole trough");
        assertEquals(List.of(new Rect(60, 44, 9, 4)), VanillaMarkShapes.troughFill(60, 44, 9, 18), "half the fuel lights the trough's left half");
    }

    @Test
    void theBubblesKeepToVanillasBoxAndFillFromTheTroughUp() {
        Rect box = VanillaMarkShapes.BREWING_BUBBLES;
        List<Rect> dots = VanillaMarkShapes.bubbles(box.x(), box.y());
        for (Rect dot : dots) {
            assertTrue(VanillaMarkShapes.within(dot, box), "the bubble " + dot + " should lie inside (63, 14) 12 x 29");
            assertTrue(dot.width() >= 1 && dot.width() <= 2 && dot.height() == dot.width(), "a bubble is a dot of 1 or 2 px: " + dot);
            for (Rect other : dots) {
                if (other != dot) {
                    Rect grown = new Rect(dot.x() - 1, dot.y() - 1, dot.width() + 2, dot.height() + 2);
                    assertFalse(VanillaMarkShapes.overlaps(grown, other), "two bubbles touch, so they read as one: " + dot + " and " + other);
                }
            }
        }
        assertTrue(VanillaMarkShapes.bubblesShown(box.x(), box.y(), 0, 29).isEmpty(), "vanilla's 0 shows no bubble");
        assertEquals(dots, VanillaMarkShapes.bubblesShown(box.x(), box.y(), 29, 29), "vanilla's 29 shows them all");
        int before = 0;
        for (int shown : new int[] {6, 11, 16, 20, 24, 29}) {
            List<Rect> seen = VanillaMarkShapes.bubblesShown(box.x(), box.y(), shown, 29);
            int top = box.y() + 29 - shown;
            for (Rect dot : dots) {
                assertEquals(dot.y() >= top, seen.contains(dot), "at " + shown + " of 29 a bubble shows only wholly in the bottom rows: " + dot);
            }
            assertTrue(seen.size() > before, "each of vanilla's lengths shows more bubbles than the last, from the trough up: " + shown);
            before = seen.size();
        }
    }

    @Test
    void theBrewingArrowLiesInJeisAreaAndFillsFromTheTopToItsTip() {
        Rect arrow = VanillaMarkShapes.BREWING_ARROW;
        assertEquals(new Rect(97, 16, 9, 28), arrow, "the arrow fills vanilla's progress sprite box");
        assertTrue(VanillaMarkShapes.within(arrow, JEI_BREWING_AREA),
                "the arrow should lie inside JEI's brewing click area (97, 16, 14 x 30), so a hover over it still says \"Show all recipes\"");
        assertTrue(VanillaMarkShapes.clear(arrow, brewingWells()), "the arrow should overlap no well");
        Set<Integer> whole = pixels(VanillaMarkShapes.arrowDown(arrow));
        for (Rect part : VanillaMarkShapes.arrowDown(arrow)) {
            assertTrue(VanillaMarkShapes.within(part, arrow), "every part of the arrow should keep to its box: " + part);
        }
        int tipX = arrow.x() + arrow.width() / 2;
        int tipY = arrow.y() + arrow.height() - 1;
        assertTrue(whole.contains(tipX * 1000 + tipY), "the arrow's tip is one pixel on the middle column at its foot");
        assertFalse(whole.contains((tipX - 1) * 1000 + tipY), "and only one");
        for (int pixel : whole) {
            int mirrored = 2 * tipX - pixel / 1000;
            assertTrue(whole.contains(mirrored * 1000 + pixel % 1000), "the arrow is even about its middle column, its head narrowing 2 px a row: "
                    + pixel / 1000 + ", " + pixel % 1000 + " has no twin at " + mirrored);
        }
        assertTrue(VanillaMarkShapes.arrowDownFill(arrow, 0, 28).isEmpty(), "a stand not brewing has no fill, only the empty arrow");
        assertEquals(whole, pixels(VanillaMarkShapes.arrowDownFill(arrow, 28, 28)), "the full fill is the whole arrow, tip and all");
        for (int filled = 1; filled < 28; filled++) {
            Set<Integer> shown = pixels(VanillaMarkShapes.arrowDownFill(arrow, filled, 28));
            assertFalse(shown.isEmpty(), "a brew just begun (" + filled + " of 28) shows some fill");
            for (int pixel : whole) {
                assertEquals(pixel % 1000 < arrow.y() + filled, shown.contains(pixel),
                        "at " + filled + " of 28 the arrow is filled down to row " + (arrow.y() + filled) + " and no further: " + pixel / 1000 + ", " + pixel % 1000);
            }
        }
    }

    @Test
    void theHintsSitInsideTheirWellsDarkMiddleOverTheRightSlots() {
        assertTrue(VanillaMarkShapes.brewingHint(3, 79, 17).isEmpty(), "the ingredient's well gets no hint");
        assertTrue(VanillaMarkShapes.brewingHint(5, 0, 0).isEmpty(), "nor a slot past the stand's five");
        for (int slot = 0; slot <= 2; slot++) {
            assertEquals(VanillaMarkShapes.bottle(10, 20), VanillaMarkShapes.brewingHint(slot, 10, 20), "bottle slot " + slot + " gets the bottle");
        }
        assertEquals(VanillaMarkShapes.blaze(10, 20), VanillaMarkShapes.brewingHint(4, 10, 20), "the fuel slot gets the blaze powder");
        Rect item = new Rect(10, 20, VanillaMarkShapes.ITEM, VanillaMarkShapes.ITEM);
        for (List<Rect> glyph : List.of(VanillaMarkShapes.bottle(10, 20), VanillaMarkShapes.blaze(10, 20))) {
            assertTrue(pixels(glyph).size() >= 20, "a hint has enough pixels to read at GUI scale 2");
            for (Rect part : glyph) {
                assertTrue(VanillaMarkShapes.within(part, new Rect(item.x() + 1, item.y() + 1, 14, 14)), "a hint keeps 1 px clear of its item square: " + part);
            }
        }
    }

    @Test
    void everyBrewingMarkLiesInsideTheImage() {
        List<Rect> all = new ArrayList<>(VanillaMarkShapes.BREWING_FUEL_PIPE);
        all.addAll(VanillaMarkShapes.brewingTubes());
        all.addAll(VanillaMarkShapes.troughEdge());
        all.addAll(VanillaMarkShapes.bubbleGlass());
        all.add(VanillaMarkShapes.BREWING_ARROW);
        all.add(VanillaMarkShapes.BREWING_BUBBLES);
        for (Rect mark : all) {
            assertTrue(VanillaMarkShapes.within(mark, BREWING_IMAGE), mark + " should lie inside the image");
        }
    }

    @Test
    void abutMeansSideToSideNotOverlapOrCorner() {
        Rect a = new Rect(0, 0, 4, 4);
        assertTrue(VanillaMarkShapes.abut(a, new Rect(4, 1, 2, 2)), "right side");
        assertTrue(VanillaMarkShapes.abut(a, new Rect(1, 4, 2, 2)), "bottom side");
        assertFalse(VanillaMarkShapes.abut(a, new Rect(4, 4, 2, 2)), "a corner touch is not meeting");
        assertFalse(VanillaMarkShapes.abut(a, new Rect(3, 1, 2, 2)), "an overlap is not meeting");
        assertFalse(VanillaMarkShapes.abut(a, new Rect(5, 1, 2, 2)), "a gap is not meeting");
    }

    /** {@code EnchantmentScreen}'s image. */
    private static final Rect ENCHANTING_IMAGE = new Rect(0, 0, 176, 166);

    /** {@code EnchantmentMenu}'s slots as vanilla places them: the item at 15, 47, the lapis at 35, 47, then the player's 36. */
    private static List<Rect> enchantingWells() {
        List<SlotSpot> slots = new ArrayList<>();
        slots.add(new SlotSpot(15, 47, true, false, false, true));
        slots.add(new SlotSpot(35, 47, true, false, false, true));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                slots.add(new SlotSpot(8 + col * 18, 84 + row * 18, true, true, false, true));
            }
        }
        for (int col = 0; col < 9; col++) {
            slots.add(new SlotSpot(8 + col * 18, 142, true, true, false, true));
        }
        return VanillaKitLayout.wells(slots, ENCHANTING_IMAGE.width(), ENCHANTING_IMAGE.height());
    }

    /**
     * The kit's option rows are vanilla's click rects ({@code EnchantmentScreen.mouseClicked}: 108 x 19 at 60, 14 + 19 x row), so a click
     * lands where the row is drawn; together they fill the options' pane inside its 1 px edge, and no two overlap.
     */
    @Test
    void theOptionRowsAreVanillasClickRectsAndFillTheirPane() {
        Rect pane = VanillaMarkShapes.ENCHANTING_OPTIONS;
        Rect inside = new Rect(pane.x() + 1, pane.y() + 1, pane.width() - 2, pane.height() - 2);
        int area = 0;
        for (int row = 0; row < 3; row++) {
            Rect rect = VanillaMarkShapes.enchantingRow(row);
            assertEquals(new Rect(60, 14 + 19 * row, 108, 19), rect, "row " + row + " is vanilla's click rect");
            assertTrue(VanillaMarkShapes.within(rect, inside), "row " + row + " lies inside the pane's edge");
            area += rect.width() * rect.height();
            for (int other = row + 1; other < 3; other++) {
                assertFalse(VanillaMarkShapes.overlaps(rect, VanillaMarkShapes.enchantingRow(other)), "rows " + row + " and " + other + " overlap");
            }
            // Vanilla draws the level sprite 1 px in from the row's top left (i1 + 1, j + 15 + 19 x row), 16 x 16.
            Rect chip = new Rect(rect.x() + 1, rect.y() + 1, VanillaMarkShapes.CHIP, VanillaMarkShapes.CHIP);
            assertTrue(VanillaMarkShapes.within(chip, rect), "row " + row + "'s level chip lies inside it");
        }
        assertEquals(inside.width() * inside.height(), area, "the three rows fill the pane's inside");
    }

    /**
     * The two panes lie inside the image, clear of every well and of each other; the book's is centred on the book (vanilla draws it about
     * x 33) and keeps a row clear above the item's and the lapis' wells; both tops are level and below the title's letters (6 to 12).
     */
    @Test
    void theEnchantingPanesKeepClearOfTheWellsAndTheTitle() {
        Rect book = VanillaMarkShapes.ENCHANTING_BOOK;
        Rect options = VanillaMarkShapes.ENCHANTING_OPTIONS;
        List<Rect> wells = enchantingWells();
        assertEquals(38, wells.size(), "the item, the lapis and the player's 36");
        for (Rect pane : List.of(book, options)) {
            assertTrue(VanillaMarkShapes.within(pane, ENCHANTING_IMAGE), pane + " lies inside the image");
            assertTrue(VanillaMarkShapes.clear(pane, wells), pane + " overlaps a well");
            assertTrue(pane.y() > 12, pane + " keeps below the title's letters");
        }
        assertFalse(VanillaMarkShapes.overlaps(book, options), "the panes overlap");
        assertEquals(options.y(), book.y(), "the panes' tops are level");
        assertEquals(33, book.x() + (book.width() - 1) / 2, "the book's pane is centred on the book");
        assertEquals(1, book.width() % 2, "on one middle column");
        int wellsTop = 46;
        assertTrue(book.y() + book.height() < wellsTop, "a row clear above the item's and lapis' wells");
        assertTrue(book.x() < 14 && book.x() + book.width() > 52, "the book's pane is as wide as the two wells below it, and more");
    }

    /**
     * A level chip shows its option's place in pips, as a die does: one, two or three, each 4 px, inside the chip's edge with a pixel clear,
     * none sharing a pixel, and the set centred on the chip's middle; none for any other number. Its edge is 1 px all round, no pixel twice.
     */
    @Test
    void aLevelChipShowsItsPlaceInPips() {
        int x = 61;
        int y = 15;
        int chip = VanillaMarkShapes.CHIP;
        Rect clearInside = new Rect(x + 2, y + 2, chip - 4, chip - 4);
        for (int pips = 1; pips <= 3; pips++) {
            List<Rect> shown = VanillaMarkShapes.chipPips(x, y, pips);
            assertEquals(pips, shown.size(), pips + " pips");
            int left = Integer.MAX_VALUE;
            int top = Integer.MAX_VALUE;
            int right = Integer.MIN_VALUE;
            int bottom = Integer.MIN_VALUE;
            for (int one = 0; one < shown.size(); one++) {
                Rect pip = shown.get(one);
                assertEquals(VanillaMarkShapes.CHIP_PIP, pip.width(), "a pip's width");
                assertEquals(VanillaMarkShapes.CHIP_PIP, pip.height(), "a pip's height");
                assertTrue(VanillaMarkShapes.within(pip, clearInside), pips + " pips: " + pip + " keeps a pixel clear of the edge");
                for (int other = one + 1; other < shown.size(); other++) {
                    assertFalse(VanillaMarkShapes.overlaps(pip, shown.get(other)), pips + " pips: two share a pixel");
                }
                left = Math.min(left, pip.x());
                top = Math.min(top, pip.y());
                right = Math.max(right, pip.x() + pip.width());
                bottom = Math.max(bottom, pip.y() + pip.height());
            }
            assertEquals(2 * x + chip, left + right, pips + " pips are centred across the chip");
            assertEquals(2 * y + chip, top + bottom, pips + " pips are centred down the chip");
        }
        assertEquals(List.of(), VanillaMarkShapes.chipPips(x, y, 0), "no pips for 0");
        assertEquals(List.of(), VanillaMarkShapes.chipPips(x, y, 4), "nor for 4");
        Set<Long> edge = new HashSet<>();
        for (Rect rect : VanillaMarkShapes.chipEdge(x, y)) {
            for (int px = rect.x(); px < rect.x() + rect.width(); px++) {
                for (int py = rect.y(); py < rect.y() + rect.height(); py++) {
                    assertTrue(px == x || px == x + chip - 1 || py == y || py == y + chip - 1, "an edge pixel inside the chip at " + px + ", " + py);
                    assertTrue(edge.add(((long) px << 32) | py), "an edge pixel drawn twice at " + px + ", " + py);
                }
            }
        }
        assertEquals(4 * chip - 4, edge.size(), "the edge goes all round");
    }

    /** {@code BeaconScreen}'s image. */
    private static final Rect BEACON_IMAGE = new Rect(0, 0, 230, 219);

    /** {@code BeaconMenu}'s slots as vanilla places them: the payment at 136, 110, then the player's 27 from 36, 137 and the hotbar at 195. */
    private static List<SlotSpot> beaconSlots() {
        List<SlotSpot> slots = new ArrayList<>();
        slots.add(new SlotSpot(136, 110, true, false, false, false));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                slots.add(new SlotSpot(36 + col * 18, 137 + row * 18, true, true, false, true));
            }
        }
        for (int col = 0; col < 9; col++) {
            slots.add(new SlotSpot(36 + col * 18, 195, true, true, false, true));
        }
        return slots;
    }

    private static List<Rect> beaconWells() {
        return VanillaKitLayout.wells(beaconSlots(), BEACON_IMAGE.width(), BEACON_IMAGE.height());
    }

    /**
     * The primary effect buttons as {@code BeaconScreen.init} places them, 22 px squares: tier i's row at y 22 + 25 i, its n effects
     * ({@code BeaconBlockEntity.BEACON_EFFECTS}: 2, 2 and 1) centred on x 76, 24 apart.
     */
    private static List<Rect> beaconPrimaryButtons() {
        List<Rect> buttons = new ArrayList<>();
        int[] effects = {2, 2, 1};
        for (int tier = 0; tier < effects.length; tier++) {
            int span = effects[tier] * 22 + (effects[tier] - 1) * 2;
            for (int index = 0; index < effects[tier]; index++) {
                buttons.add(new Rect(76 + index * 24 - span / 2, 22 + tier * 25, 22, 22));
            }
        }
        return buttons;
    }

    /** The secondary row (Regeneration and the primary's level II, centred on x 167 at y 47), then the confirm and the cancel. */
    private static List<Rect> beaconSecondaryButtons() {
        int span = 2 * 22 + 2;
        return List.of(new Rect(167 - span / 2, 47, 22, 22), new Rect(167 + 24 - span / 2, 47, 22, 22));
    }

    private static final List<Rect> BEACON_CONFIRM_CANCEL = List.of(new Rect(164, 107, 22, 22), new Rect(190, 107, 22, 22));
    /** The payment items vanilla draws on the panel after its background: netherite, emerald, diamond, gold and iron. */
    private static final List<Rect> BEACON_PAYMENT_ITEMS = List.of(new Rect(20, 109, 16, 16), new Rect(41, 109, 16, 16), new Rect(63, 109, 16, 16),
            new Rect(86, 109, 16, 16), new Rect(108, 109, 16, 16));

    private static List<Rect> beaconButtons() {
        List<Rect> all = new ArrayList<>(beaconPrimaryButtons());
        all.addAll(beaconSecondaryButtons());
        all.addAll(BEACON_CONFIRM_CANCEL);
        return all;
    }

    @Test
    void theTierMarksLieInsideTheirBoxesAndPanesAndOffTheButtons() {
        assertEquals(4, VanillaMarkShapes.BEACON_TIERS.size(), "a mark for each of the four tiers");
        for (int index = 0; index < VanillaMarkShapes.BEACON_TIERS.size(); index++) {
            Rect box = VanillaMarkShapes.BEACON_TIERS.get(index);
            assertEquals(new Rect(box.x(), box.y(), 19, 20), box, "tier " + (index + 1) + "'s box is vanilla's 19 x 20");
            Rect pane = index < 3 ? VanillaMarkShapes.BEACON_PRIMARY_PANE : VanillaMarkShapes.BEACON_SECONDARY_PANE;
            assertTrue(VanillaMarkShapes.within(box, inner(pane)), "tier " + (index + 1) + "'s box should lie inside its pane's edge");
            List<Rect> mark = new ArrayList<>(VanillaMarkShapes.tierBuilt(box.x(), box.y(), index + 1));
            mark.addAll(VanillaMarkShapes.tierUnbuilt(box.x(), box.y(), index + 1));
            for (Rect part : mark) {
                assertTrue(VanillaMarkShapes.within(part, box), part + " of tier " + (index + 1) + "'s mark should lie inside its box " + box);
                for (Rect button : beaconButtons()) {
                    assertFalse(VanillaMarkShapes.overlaps(part, button), part + " of tier " + (index + 1) + "'s mark lies on the button " + button);
                }
            }
            assertTrue(VanillaMarkShapes.clear(box, beaconWells()), "tier " + (index + 1) + "'s box should be clear of every well");
        }
        // The primary rows' marks stand level with their rows, left of them; the fourth over the secondary row.
        List<Rect> primary = beaconPrimaryButtons();
        for (int tier = 0; tier < 3; tier++) {
            Rect box = VanillaMarkShapes.BEACON_TIERS.get(tier);
            int rowY = 22 + tier * 25;
            assertTrue(box.y() == rowY, "tier " + (tier + 1) + "'s mark starts level with its row at " + rowY);
            for (Rect button : primary) {
                assertTrue(box.x() + box.width() <= button.x(), "tier " + (tier + 1) + "'s mark should stand left of every primary button");
            }
        }
        Rect fourth = VanillaMarkShapes.BEACON_TIERS.get(3);
        for (Rect button : beaconSecondaryButtons()) {
            assertTrue(fourth.y() + fourth.height() <= button.y(), "the fourth tier's mark should stand over the secondary row");
        }
    }

    @Test
    void aTierMarkBuildsItsTopLayersAndLeavesTheRestUnbuilt() {
        for (int tier = 1; tier <= VanillaMarkShapes.BEACON_LAYERS; tier++) {
            List<Rect> built = VanillaMarkShapes.tierBuilt(0, 0, tier);
            List<Rect> unbuilt = VanillaMarkShapes.tierUnbuilt(0, 0, tier);
            assertEquals(tier + 2, built.size(), "tier " + tier + ": the beam, the beacon and " + tier + " layers");
            assertEquals(VanillaMarkShapes.BEACON_LAYERS - tier, unbuilt.size(), "tier " + tier + ": the layers it does not need");
            Set<Long> pixels = new HashSet<>();
            List<Rect> all = new ArrayList<>(built);
            all.addAll(unbuilt);
            for (Rect part : all) {
                for (int x = part.x(); x < part.x() + part.width(); x++) {
                    for (int y = part.y(); y < part.y() + part.height(); y++) {
                        assertTrue(pixels.add((long) x << 32 | y), "tier " + tier + "'s mark fills " + x + ", " + y + " twice");
                    }
                }
            }
            // Built layers are the top ones: every built layer above every unbuilt one.
            for (Rect layer : built.subList(2, built.size())) {
                for (Rect rest : unbuilt) {
                    assertTrue(layer.y() + layer.height() < rest.y(), "tier " + tier + ": a built layer below one not built");
                }
            }
        }
        // The pyramid: each layer 4 px wider than the one above, centred on the beam, the foot the box's width on its last row.
        Rect beam = VanillaMarkShapes.tierBuilt(0, 0, 0).get(0);
        Rect beacon = VanillaMarkShapes.tierBuilt(0, 0, 0).get(1);
        assertEquals(beam.y() + beam.height(), beacon.y(), "the beam ends on the beacon");
        List<Rect> layers = VanillaMarkShapes.tierUnbuilt(0, 0, 0);
        assertEquals(VanillaMarkShapes.BEACON_LAYERS, layers.size(), "an unbuilt mark is every layer");
        for (int layer = 0; layer < layers.size(); layer++) {
            Rect part = layers.get(layer);
            assertEquals(beam.x() * 2 + 1, part.x() * 2 + part.width(), "layer " + layer + " is centred on the beam");
            if (layer > 0) {
                assertEquals(layers.get(layer - 1).width() + 4, part.width(), "layer " + layer + " is 4 px wider than the one above");
                assertEquals(layers.get(layer - 1).y() + layers.get(layer - 1).height() + 1, part.y(), "layer " + layer + " is a row below the one above");
            }
        }
        Rect foot = layers.get(layers.size() - 1);
        assertEquals(new Rect(0, 18, 19, 2), foot, "the foot is the box's width on its last two rows");
        assertTrue(beacon.y() + beacon.height() < layers.get(0).y(), "a row between the beacon and the top layer");
    }

    @Test
    void thePanesHoldTheirHalvesAndClearTheWellsAndEachOther() {
        Rect left = VanillaMarkShapes.BEACON_PRIMARY_PANE;
        Rect right = VanillaMarkShapes.BEACON_SECONDARY_PANE;
        assertTrue(VanillaMarkShapes.within(left, BEACON_IMAGE) && VanillaMarkShapes.within(right, BEACON_IMAGE), "both panes inside the image");
        assertFalse(VanillaMarkShapes.overlaps(left, right), "the panes share no pixel");
        assertTrue(VanillaMarkShapes.clearAll(List.of(left, right), beaconWells()), "no well under a pane");
        for (Rect button : beaconPrimaryButtons()) {
            assertTrue(VanillaMarkShapes.within(button, inner(left)), button + " should lie inside the primary pane's edge");
        }
        for (Rect button : beaconSecondaryButtons()) {
            assertTrue(VanillaMarkShapes.within(button, inner(right)), button + " should lie inside the secondary pane's edge");
        }
        for (Rect button : BEACON_CONFIRM_CANCEL) {
            assertFalse(VanillaMarkShapes.overlaps(button, left) || VanillaMarkShapes.overlaps(button, right), button + " sits below the panes");
        }
        // The labels: drawn centred on 62 and 169 at row 10, 9 rows tall, the font's height; each inside its pane's edge.
        assertTrue(left.x() < 62 && 62 < left.x() + left.width() && left.y() < 10 && 19 <= left.y() + left.height() - 1, "the primary label in its pane");
        assertTrue(right.x() < 169 && 169 < right.x() + right.width() && right.y() < 10, "the secondary label in its pane");
    }

    @Test
    void theSlashesRunUnbrokenBetweenThePaymentItems() {
        assertEquals(BEACON_PAYMENT_ITEMS.size() - 1, VanillaMarkShapes.BEACON_SLASHES.size(), "a slash between each two payment items");
        for (int index = 0; index < VanillaMarkShapes.BEACON_SLASHES.size(); index++) {
            Rect box = VanillaMarkShapes.BEACON_SLASHES.get(index);
            Rect before = BEACON_PAYMENT_ITEMS.get(index);
            Rect after = BEACON_PAYMENT_ITEMS.get(index + 1);
            assertTrue(before.x() + before.width() <= box.x() && box.x() + box.width() <= after.x(), box + " should stand between " + before + " and " + after);
            assertTrue(VanillaMarkShapes.clear(box, beaconWells()), box + " should be clear of every well");
            assertTrue(VanillaMarkShapes.within(box, BEACON_IMAGE), box + " inside the image");
            List<Rect> slash = VanillaMarkShapes.slash(box);
            assertEquals(box.width(), slash.size(), "one rectangle a column");
            int next = box.y();
            for (int column = 0; column < slash.size(); column++) {
                Rect part = slash.get(column);
                assertTrue(VanillaMarkShapes.within(part, box), part + " inside " + box);
                assertEquals(box.x() + box.width() - 1 - column, part.x(), "the slash leans right: its right column at the top");
                assertEquals(next, part.y(), "column " + column + " starts where the one before ended, so the slash is unbroken");
                assertTrue(part.height() > 0, "every column shows");
                next = part.y() + part.height();
            }
            assertEquals(box.y() + box.height(), next, "the slash runs the box's whole height");
        }
    }

    @Test
    void theTickAndTheCrossFitTheIconBoxFillingNoPixelTwice() {
        Rect icon = new Rect(0, 0, VanillaMarkShapes.BEACON_ICON, VanillaMarkShapes.BEACON_ICON);
        for (List<Rect> mark : List.of(VanillaMarkShapes.tick(0, 0), VanillaMarkShapes.cross(0, 0))) {
            Set<Long> pixels = new HashSet<>();
            for (Rect part : mark) {
                assertTrue(VanillaMarkShapes.within(part, icon), part + " should lie inside the icon box");
                for (int x = part.x(); x < part.x() + part.width(); x++) {
                    for (int y = part.y(); y < part.y() + part.height(); y++) {
                        assertTrue(pixels.add((long) x << 32 | y), "a pixel filled twice at " + x + ", " + y);
                    }
                }
            }
        }
        // The tick: each column's stroke meets the next one's, side to side or overlapping a row, so it reads as one line.
        List<Rect> tick = VanillaMarkShapes.tick(0, 0);
        for (int column = 1; column < tick.size(); column++) {
            Rect a = tick.get(column - 1);
            Rect b = tick.get(column);
            assertTrue(a.y() < b.y() + b.height() && b.y() < a.y() + a.height(), "the tick breaks between columns " + (column - 1) + " and " + column);
        }
        assertTrue(tick.get(tick.size() - 1).y() < tick.get(0).y(), "the tick's long stroke ends higher than its short one starts");
        // The cross: a mirror image left to right and top to bottom, centred in the icon box.
        Set<Long> cross = new HashSet<>();
        for (Rect part : VanillaMarkShapes.cross(0, 0)) {
            for (int x = part.x(); x < part.x() + part.width(); x++) {
                for (int y = part.y(); y < part.y() + part.height(); y++) {
                    cross.add((long) x << 32 | y);
                }
            }
        }
        int last = VanillaMarkShapes.BEACON_ICON - 1;
        for (long pixel : cross) {
            int x = (int) (pixel >> 32);
            int y = (int) pixel;
            assertTrue(cross.contains((long) (last - x) << 32 | y), "the cross is not a mirror image left to right at " + x + ", " + y);
            assertTrue(cross.contains((long) x << 32 | (last - y)), "the cross is not a mirror image top to bottom at " + x + ", " + y);
        }
        int side = VanillaMarkShapes.BEACON_CROSS;
        int from = (VanillaMarkShapes.BEACON_ICON - side) / 2;
        assertTrue(cross.contains((long) from << 32 | from) && cross.contains((long) (from + side - 1) << 32 | from), "the cross reaches its square's corners");
    }

    /** {@code ItemCombinerScreen}'s image: the anvil's and the smithing table's. */
    private static final Rect COMBINER_IMAGE = new Rect(0, 0, 176, 166);
    /** JEI's anvil recipe area on the anvil's screen (JEI 19's vanilla plugin: 102, 48, 22 x 15), and its smithing area (68, 49, 22 x 15). */
    private static final Rect JEI_ANVIL_AREA = new Rect(102, 48, 22, 15);
    private static final Rect JEI_SMITHING_AREA = new Rect(68, 49, 22, 15);
    /** Where each screen's title starts ({@code AnvilScreen}: x 60; {@code SmithingScreen}: 44): the hammer stays left of it. */
    private static final int ANVIL_TITLE_X = 60;
    private static final int SMITHING_TITLE_X = 44;
    /** Each screen's own slots, as {@code AnvilMenu} and {@code SmithingMenu} place them, the result last. */
    private static final int[][] ANVIL_SLOTS = {{27, 47}, {76, 47}, {134, 47}};
    private static final int[][] SMITHING_SLOTS = {{8, 48}, {26, 48}, {44, 48}, {98, 48}};

    /** An item combiner's slots as vanilla places them: its own ({@code ItemCombinerMenuSlotDefinition}), then the player's 36. */
    private static List<SlotSpot> combinerSlots(int[][] own) {
        List<SlotSpot> slots = new ArrayList<>();
        for (int[] slot : own) {
            slots.add(new SlotSpot(slot[0], slot[1], true, false, false, true));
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

    /** The wells of a combiner's slots, and the result well round its result slot (the last of {@code own}). */
    private static List<Rect> combinerWells(int[][] own) {
        List<Rect> wells = new ArrayList<>(VanillaKitLayout.wells(combinerSlots(own), COMBINER_IMAGE.width(), COMBINER_IMAGE.height()));
        int[] result = own[own.length - 1];
        wells.add(VanillaMarkShapes.resultWell(result[0], result[1]));
        return wells;
    }

    /** Every mark of one combiner screen, in its image: the hammer's head and handle, the plus, the arrow and the refused mark. */
    private static List<List<Rect>> combinerMarks(VanillaMarkShapes.CombinerMarks marks, Rect error) {
        Rect hammer = marks.hammer();
        List<List<Rect>> all = new ArrayList<>();
        all.add(VanillaMarkShapes.hammerHead(hammer.x(), hammer.y()));
        all.add(VanillaMarkShapes.hammerHandle(hammer.x(), hammer.y()));
        if (marks.plus() != null) {
            all.add(VanillaMarkShapes.plus(marks.plus()));
        }
        all.add(VanillaMarkShapes.arrowRight(marks.arrow()));
        all.add(VanillaMarkShapes.refused(error.x(), error.y(), error.width(), error.height()));
        return all;
    }

    @Test
    void theAnvilAndSmithingMarksKeepToVanillasPlacesClearOfEveryWell() {
        assertTrue(VanillaMarkShapes.within(VanillaMarkShapes.ANVIL_ARROW, JEI_ANVIL_AREA), "the anvil's arrow lies in JEI's anvil area");
        assertTrue(VanillaMarkShapes.within(VanillaMarkShapes.SMITHING_ARROW, JEI_SMITHING_AREA), "the smithing arrow lies in JEI's smithing area");
        assertTrue(VanillaMarkShapes.within(VanillaMarkShapes.ANVIL_ARROW, VanillaMarkShapes.ANVIL_ERROR), "the anvil's arrow lies in its error box");
        assertTrue(VanillaMarkShapes.within(VanillaMarkShapes.SMITHING_ARROW, VanillaMarkShapes.SMITHING_ERROR), "the smithing arrow lies in its error box");
        assertEquals(new Rect(99, 45, 28, 21), VanillaMarkShapes.ANVIL_ERROR, "AnvilScreen.renderErrorIcon's box");
        assertEquals(new Rect(65, 46, 28, 21), VanillaMarkShapes.SMITHING_ERROR, "SmithingScreen.renderErrorIcon's box");
        record Screen(String name, VanillaMarkShapes.CombinerMarks marks, Rect error, int[][] slots, int titleX) {}
        for (Screen screen : List.of(new Screen("anvil", VanillaMarkShapes.ANVIL, VanillaMarkShapes.ANVIL_ERROR, ANVIL_SLOTS, ANVIL_TITLE_X),
                new Screen("smithing table", VanillaMarkShapes.SMITHING, VanillaMarkShapes.SMITHING_ERROR, SMITHING_SLOTS, SMITHING_TITLE_X))) {
            List<Rect> wells = combinerWells(screen.slots());
            for (Rect well : wells) {
                assertTrue(VanillaMarkShapes.within(well, COMBINER_IMAGE), "the " + screen.name() + "'s well " + well + " lies inside the image");
            }
            Rect hammer = screen.marks().hammer();
            assertTrue(hammer.x() + hammer.width() <= screen.titleX(), "the " + screen.name() + "'s hammer keeps left of its title");
            for (List<Rect> mark : combinerMarks(screen.marks(), screen.error())) {
                for (Rect part : mark) {
                    assertTrue(VanillaMarkShapes.within(part, COMBINER_IMAGE), "the " + screen.name() + "'s mark " + part + " lies inside the image");
                    assertTrue(VanillaMarkShapes.clear(part, wells), "the " + screen.name() + "'s mark " + part + " overlaps no well");
                }
            }
            for (Rect part : VanillaMarkShapes.refused(screen.error().x(), screen.error().y(), screen.error().width(), screen.error().height())) {
                assertTrue(VanillaMarkShapes.within(part, screen.error()), "the " + screen.name() + "'s refused mark lies inside its error box");
            }
        }
        assertEquals(VanillaMarkShapes.ANVIL, VanillaMarkShapes.combinerMarks(VanillaKitLayout.ANVIL_TEXTURE), "the anvil's texture gives its marks");
        assertEquals(VanillaMarkShapes.SMITHING, VanillaMarkShapes.combinerMarks(VanillaKitLayout.SMITHING_TEXTURE), "and the smithing table's its");
        assertEquals(null, VanillaMarkShapes.combinerMarks("somemod:textures/gui/container/press.png"), "a mod's own texture has none: it keeps its art");
    }

    @Test
    void theRenameFieldHoldsTheEditBoxInsideItsEdgeClearOfTheOtherMarks() {
        Rect field = VanillaMarkShapes.ANVIL_FIELD;
        assertTrue(VanillaMarkShapes.within(field, COMBINER_IMAGE), "the field lies inside the image");
        assertTrue(VanillaMarkShapes.within(VanillaMarkShapes.ANVIL_EDIT_BOX, inner(field)),
                "the EditBox's text and caret lie inside the field's 1 px edge, so the edge never runs through the name");
        assertTrue(VanillaMarkShapes.clear(field, combinerWells(ANVIL_SLOTS)), "the field overlaps no well");
        assertFalse(VanillaMarkShapes.overlaps(field, VanillaMarkShapes.ANVIL_HAMMER), "the field clears the hammer");
        assertFalse(VanillaMarkShapes.overlaps(field, VanillaMarkShapes.ANVIL_ERROR), "the field clears the error box");
    }

    @Test
    void theHammerIsOneHeadOnOneHandleFillingNoPixelTwice() {
        Rect square = new Rect(0, 0, VanillaMarkShapes.HAMMER, VanillaMarkShapes.HAMMER);
        List<Rect> head = VanillaMarkShapes.hammerHead(0, 0);
        List<Rect> handle = VanillaMarkShapes.hammerHandle(0, 0);
        assertFalse(head.isEmpty() || handle.isEmpty(), "a head and a handle");
        List<Rect> both = new ArrayList<>(head);
        both.addAll(handle);
        Set<Integer> headPixels = pixels(head);
        Set<Integer> handlePixels = pixels(handle);
        pixels(both);
        for (Rect part : both) {
            assertTrue(VanillaMarkShapes.within(part, square), part + " lies inside the hammer's square");
        }
        // The handle meets the head side to side, so the two read as one tool.
        boolean meets = false;
        for (int pixel : handlePixels) {
            int x = pixel / 1000;
            int y = pixel % 1000;
            meets |= headPixels.contains((x + 1) * 1000 + y) || headPixels.contains(x * 1000 + y - 1);
        }
        assertTrue(meets, "the handle reaches the head");
        // The handle's foot at the bottom left, the head at the top right.
        assertTrue(handlePixels.stream().anyMatch(p -> p / 1000 < 6 && p % 1000 > VanillaMarkShapes.HAMMER - 6), "the handle starts at the bottom left");
        assertTrue(headPixels.stream().allMatch(p -> p / 1000 > 8 && p % 1000 < 22), "the head stands at the top right");
        assertTrue(headPixels.size() > handlePixels.size() / 2, "the head is no stub");
    }

    @Test
    void thePlusFillsItsBoxAsACrossOfThreeBars() {
        Rect box = VanillaMarkShapes.ANVIL_PLUS;
        Set<Integer> plus = pixels(VanillaMarkShapes.plus(box));
        for (Rect part : VanillaMarkShapes.plus(box)) {
            assertTrue(VanillaMarkShapes.within(part, box), part + " lies inside the plus's box");
        }
        int lastX = box.x() + box.width() - 1;
        int lastY = box.y() + box.height() - 1;
        for (int pixel : plus) {
            int x = pixel / 1000;
            int y = pixel % 1000;
            assertTrue(plus.contains((box.x() + lastX - x) * 1000 + y) && plus.contains(x * 1000 + box.y() + lastY - y),
                    "the plus is a mirror image both ways at " + x + ", " + y);
        }
        int midX = box.x() + box.width() / 2;
        int midY = box.y() + box.height() / 2;
        assertTrue(plus.contains(box.x() * 1000 + midY) && plus.contains(lastX * 1000 + midY), "the bar reaches both sides");
        assertTrue(plus.contains(midX * 1000 + box.y()) && plus.contains(midX * 1000 + lastY), "the upright reaches the top and the bottom");
        assertFalse(plus.contains(box.x() * 1000 + box.y()), "the corners are bare");
    }

    @Test
    void theRefusedMarkCrossesTheArrowOut() {
        for (Rect[] pair : new Rect[][] {{VanillaMarkShapes.ANVIL_ERROR, VanillaMarkShapes.ANVIL_ARROW},
                {VanillaMarkShapes.SMITHING_ERROR, VanillaMarkShapes.SMITHING_ARROW}}) {
            Rect error = pair[0];
            Rect shape = pair[1];
            List<Rect> refused = VanillaMarkShapes.refused(error.x(), error.y(), error.width(), error.height());
            Set<Integer> cross = pixels(refused);
            Set<Integer> arrow = pixels(VanillaMarkShapes.arrowRight(shape));
            assertTrue(cross.stream().anyMatch(arrow::contains), "the cross lies over the arrow");
            int top = refused.stream().mapToInt(Rect::y).min().orElseThrow();
            int bottom = refused.stream().mapToInt(r -> r.y() + r.height()).max().orElseThrow();
            assertTrue(top < shape.y() && bottom > shape.y() + shape.height(), "the cross stands taller than the arrow, so it reads as a crossing out");
        }
    }

    /** JEI's grindstone recipe area on the grindstone's screen (JEI 19's vanilla plugin: 92, 31, 28 x 21). */
    private static final Rect JEI_GRINDSTONE_AREA = new Rect(92, 31, 28, 21);
    /** {@code GrindstoneMenu}'s and {@code CartographyTableMenu}'s own slots, as vanilla places them, the result last. */
    private static final int[][] GRINDSTONE_SLOTS = {{49, 19}, {49, 40}, {129, 34}};
    private static final int[][] CARTOGRAPHY_SLOTS = {{15, 15}, {15, 52}, {145, 39}};
    /** Where the titles' row ends: {@code titleLabelY} 6 (the cartography table's 4) and the font's 9 px line. */
    private static final int TITLE_BOTTOM = 15;

    @Test
    void theGrindstoneMarksKeepToVanillasPlacesClearOfEveryWell() {
        assertEquals(JEI_GRINDSTONE_AREA, VanillaMarkShapes.GRINDSTONE_ERROR, "GrindstoneScreen.renderBg's error box, which is JEI's recipe area");
        assertTrue(VanillaMarkShapes.within(VanillaMarkShapes.GRINDSTONE_ARROW, JEI_GRINDSTONE_AREA), "the arrow lies in JEI's grindstone area");
        Rect error = VanillaMarkShapes.GRINDSTONE_ERROR;
        List<Rect> refused = VanillaMarkShapes.refused(error.x(), error.y(), error.width(), error.height());
        for (Rect part : refused) {
            assertTrue(VanillaMarkShapes.within(part, JEI_GRINDSTONE_AREA), "the refused arrow " + part + " lies inside JEI's grindstone area");
        }
        assertTrue(pixels(refused).stream().anyMatch(pixels(VanillaMarkShapes.arrowRight(VanillaMarkShapes.GRINDSTONE_ARROW))::contains),
                "the refused cross lies over the arrow");
        List<Rect> wells = combinerWells(GRINDSTONE_SLOTS);
        List<Rect> housing = VanillaMarkShapes.grindstoneHousing();
        Set<Integer> outline = pixels(housing);
        for (Rect part : housing) {
            assertTrue(VanillaMarkShapes.within(part, COMBINER_IMAGE), "the housing's " + part + " lies inside the image");
            assertTrue(VanillaMarkShapes.clear(part, wells), "the housing's " + part + " overlaps no well");
            assertFalse(VanillaMarkShapes.overlaps(part, error), "the housing's " + part + " clears the error box and the arrow");
            assertTrue(part.y() >= TITLE_BOTTOM, "the housing's " + part + " stays below the title");
        }
        for (int[] input : new int[][] {GRINDSTONE_SLOTS[0], GRINDSTONE_SLOTS[1]}) {
            Rect well = new Rect(input[0] - 1, input[1] - 1, 18, 18);
            assertTrue(VanillaMarkShapes.within(well, inner(VanillaMarkShapes.GRINDSTONE_BODY)), "the body holds the input well " + well);
        }
        // Each leg's inner side runs on from the body's side below it, so the legs stand on the body and the outline has no break.
        for (int x : new int[] {VanillaMarkShapes.GRINDSTONE_BODY.x(), VanillaMarkShapes.GRINDSTONE_BODY.x() + VanillaMarkShapes.GRINDSTONE_BODY.width() - 1}) {
            for (int y = VanillaMarkShapes.GRINDSTONE_BODY.y(); y < VanillaMarkShapes.GRINDSTONE_LEFT_LEG.y() + VanillaMarkShapes.GRINDSTONE_LEFT_LEG.height(); y++) {
                assertTrue(outline.contains(x * 1000 + y), "the side at " + x + " runs unbroken through " + y);
            }
        }
        for (Rect leg : List.of(VanillaMarkShapes.GRINDSTONE_LEFT_LEG, VanillaMarkShapes.GRINDSTONE_RIGHT_LEG)) {
            assertTrue(outline.containsAll(pixels(VanillaMarkShapes.edge(leg))), "the leg " + leg + " has its whole edge");
            assertFalse(outline.contains((leg.x() + leg.width() / 2) * 1000 + leg.y() + leg.height() / 2), "the leg " + leg + " is an outline, not a fill");
        }
    }

    @Test
    void theCartographyMarksAndCardsKeepClearOfEveryWell() {
        List<Rect> wells = combinerWells(CARTOGRAPHY_SLOTS);
        assertEquals(new Rect(140, 34, 26, 26), wells.get(wells.size() - 1), "the result well stands where vanilla's result frame does");
        Rect error = VanillaMarkShapes.CARTOGRAPHY_ERROR;
        assertTrue(VanillaMarkShapes.within(VanillaMarkShapes.CARTOGRAPHY_ARROW, error), "the arrow lies in its error box");
        List<List<Rect>> marks = List.of(VanillaMarkShapes.plus(VanillaMarkShapes.CARTOGRAPHY_PLUS), VanillaMarkShapes.arrowRight(VanillaMarkShapes.CARTOGRAPHY_ARROW),
                VanillaMarkShapes.refused(error.x(), error.y(), error.width(), error.height()));
        for (List<Rect> mark : marks) {
            for (Rect part : mark) {
                assertTrue(VanillaMarkShapes.within(part, COMBINER_IMAGE), "the mark " + part + " lies inside the image");
                assertTrue(VanillaMarkShapes.clear(part, wells), "the mark " + part + " overlaps no well");
            }
        }
        assertTrue(pixels(marks.get(2)).stream().anyMatch(pixels(marks.get(1))::contains), "the refused cross lies over the arrow");
        for (Rect box : List.of(VanillaMarkShapes.MAP_CARD, VanillaMarkShapes.COPY_BACK_CARD, VanillaMarkShapes.COPY_FRONT_CARD)) {
            Rect card = VanillaMarkShapes.mapCard(box);
            assertTrue(VanillaMarkShapes.within(card, COMBINER_IMAGE), "the card " + card + " lies inside the image");
            assertTrue(VanillaMarkShapes.clear(card, wells), "the card " + card + " overlaps no well: not the result's, not the inventory's");
            assertFalse(VanillaMarkShapes.overlaps(card, error), "the card " + card + " clears the arrow's error box");
            assertTrue(card.y() >= TITLE_BOTTOM - 2, "the card " + card + " stays below the title");
        }
    }

    @Test
    void theCardsKeepTheMapsInsetAndHideWhatLiesBehind() {
        Rect card = VanillaMarkShapes.mapCard(VanillaMarkShapes.MAP_CARD);
        assertEquals(VanillaMarkShapes.MAP_CARD, card, "the map's card fills vanilla's 66 x 66 box");
        Rect art = VanillaMarkShapes.MAP_ART;
        assertEquals(List.of(4, 4, 4, 4), List.of(art.x() - card.x(), art.y() - card.y(), card.x() + card.width() - art.x() - art.width(),
                card.y() + card.height() - art.y() - art.height()), "the map lies 4 px in from the card's sides, as on vanilla's sprite");
        assertTrue(VanillaMarkShapes.within(art, VanillaMarkShapes.cardFace(card)), "the map lies on the card's face, inside its edge");
        Rect back = VanillaMarkShapes.mapCard(VanillaMarkShapes.COPY_BACK_CARD);
        Rect front = VanillaMarkShapes.mapCard(VanillaMarkShapes.COPY_FRONT_CARD);
        for (Rect[] pair : new Rect[][] {{back, VanillaMarkShapes.COPY_BACK_ART}, {front, VanillaMarkShapes.COPY_FRONT_ART}}) {
            Rect copy = pair[0];
            Rect map = pair[1];
            assertEquals(List.of(50, 50), List.of(copy.width(), copy.height()), "a copy's card is the 50 x 50 vanilla's sprite fills");
            assertEquals(List.of(3, 3, 3, 3), List.of(map.x() - copy.x(), map.y() - copy.y(), copy.x() + copy.width() - map.x() - map.width(),
                    copy.y() + copy.height() - map.y() - map.height()), "a copy's map lies 3 px in from its card's sides, as on vanilla's sprite");
        }
        assertTrue(VanillaMarkShapes.overlaps(front, VanillaMarkShapes.COPY_BACK_ART), "the front copy lies over the back one's map");
        assertEquals(0xFF, KitMarks.CARD_FACE >>> 24, "the card's face is solid, so the front copy hides the back one's map");
        Rect scaled = VanillaMarkShapes.mapCard(VanillaMarkShapes.MAP_CARD);
        Rect face = VanillaMarkShapes.cardFace(scaled);
        List<Rect> dashes = VanillaMarkShapes.scaledDashes(scaled);
        Set<Integer> dashed = pixels(dashes);
        Set<Integer> frame = pixels(VanillaMarkShapes.scaledFrame(scaled));
        Rect smaller = VanillaMarkShapes.SCALED_MAP_ART;
        assertEquals(pixels(VanillaMarkShapes.edge(new Rect(smaller.x() - 1, smaller.y() - 1, smaller.width() + 2, smaller.height() + 2))), frame,
                "the frame stands 1 px round the smaller map");
        Rect line = new Rect(scaled.x() + VanillaMarkShapes.SCALED_DASH_INSET, scaled.y() + VanillaMarkShapes.SCALED_DASH_INSET,
                scaled.width() - 2 * VanillaMarkShapes.SCALED_DASH_INSET, scaled.height() - 2 * VanillaMarkShapes.SCALED_DASH_INSET);
        Set<Integer> square = pixels(VanillaMarkShapes.edge(line));
        assertTrue(square.containsAll(dashed), "the dashes lie on the square 4 px in");
        assertTrue(dashed.size() * 5 > square.size() * 2 && dashed.size() * 5 < square.size() * 4, "a dashed line: about three in five pixels lit");
        for (Rect dash : dashes) {
            assertTrue(VanillaMarkShapes.within(dash, face), "the dash " + dash + " lies on the face, inside the edge");
            assertTrue(Math.max(dash.width(), dash.height()) <= VanillaMarkShapes.DASH, "the dash " + dash + " is no longer than a dash");
            assertFalse(VanillaMarkShapes.overlaps(dash, new Rect(smaller.x() - 1, smaller.y() - 1, smaller.width() + 2, smaller.height() + 2)),
                    "the dashes clear the smaller map's frame");
        }
    }

    @Test
    void thePadlockStandsInVanillasBoxOnTheMapsCardInADarkRim() {
        Rect box = VanillaMarkShapes.PADLOCK;
        List<Rect> face = VanillaMarkShapes.padlockFace(box.x(), box.y());
        List<Rect> rim = VanillaMarkShapes.padlockRim(box.x(), box.y());
        List<Rect> all = new ArrayList<>(face);
        all.addAll(rim);
        pixels(all);
        Set<Integer> lit = pixels(face);
        Set<Integer> dark = pixels(rim);
        for (Rect part : all) {
            assertTrue(VanillaMarkShapes.within(part, box), part + " lies inside the padlock's box");
        }
        assertTrue(VanillaMarkShapes.within(box, VanillaMarkShapes.cardFace(VanillaMarkShapes.MAP_CARD)), "the padlock stands on the map's card");
        // The only bare pixels the face touches are the shackle's opening (2 x 2, over the body): everywhere else a dark rim keeps it off
        // the map's pixels.
        Rect opening = new Rect(box.x() + 4, box.y() + 3, 2, 2);
        int faceBottom = 0;
        for (int pixel : lit) {
            int x = pixel / 1000;
            int y = pixel % 1000;
            faceBottom = Math.max(faceBottom, y);
            for (int[] step : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int next = (x + step[0]) * 1000 + y + step[1];
                if (!lit.contains(next) && !dark.contains(next)) {
                    assertTrue(VanillaMarkShapes.within(new Rect(x + step[0], y + step[1], 1, 1), opening), "the face is rimmed at " + x + ", " + y);
                }
            }
        }
        assertFalse(lit.contains(opening.x() * 1000 + opening.y()) || dark.contains(opening.x() * 1000 + opening.y()), "the shackle is open");
        int keyholeX = box.x() + box.width() / 2;
        int keyholeY = box.y() + 9;
        assertTrue(dark.contains(keyholeX * 1000 + keyholeY) && dark.contains((keyholeX - 1) * 1000 + keyholeY), "a dark keyhole in the body's middle");
        assertTrue(lit.contains((keyholeX - 2) * 1000 + keyholeY) && lit.contains((keyholeX + 1) * 1000 + keyholeY), "the face either side of it");
        assertTrue(dark.contains(box.x() * 1000 + box.y() + box.height() - 1) && faceBottom < box.y() + box.height() - 1, "the rim closes under the body");
        assertFalse(lit.contains(box.x() * 1000 + box.y()) || dark.contains(box.x() * 1000 + box.y()), "the box's top corners are bare: an arch, not a block");
    }

    @Test
    void onlyVanillasCardSpritesBecomeCards() {
        assertTrue(VanillaKitLayout.mapCardSprite("minecraft:container/cartography_table/map"));
        assertTrue(VanillaKitLayout.mapCardSprite("minecraft:container/cartography_table/duplicated_map"));
        assertTrue(VanillaKitLayout.mapCardSprite("minecraft:container/cartography_table/scaled_map"));
        assertFalse(VanillaKitLayout.mapCardSprite(VanillaKitLayout.LOCKED_SPRITE), "the padlock is drawn as a padlock, not a card");
        assertFalse(VanillaKitLayout.mapCardSprite("somemod:container/atlas/map"), "a mod's sprite keeps its art");
        assertTrue(VanillaKitLayout.ownTexture("somemod:textures/gui/container/grindstone.png", VanillaKitLayout.GRINDSTONE_TEXTURES));
        assertFalse(VanillaKitLayout.ownTexture("minecraft:textures/gui/container/cartography_table.png", VanillaKitLayout.CARTOGRAPHY_TEXTURES));
    }

    /** The stonecutter's own slots as {@code StonecutterMenu} places them: the input, then the result. */
    private static final int[][] STONECUTTER_SLOTS = {{20, 33}, {143, 33}};
    /** The loom's own slots as {@code LoomMenu} places them: the banner, the dye, the pattern, then the result. */
    private static final int[][] LOOM_SLOTS = {{13, 26}, {33, 26}, {23, 45}, {143, 57}};
    /** Each title's box: from 8, its y (the stonecutter's 5, the loom's 4), eight rows of text, room for 100 px of a long translation. */
    private static final Rect STONECUTTER_TITLE = new Rect(8, 5, 100, 8);
    private static final Rect LOOM_TITLE = new Rect(8, 4, 100, 8);

    /**
     * The thumb stands where vanilla draws its scroller ({@code renderBg}: 12 x 15 at 119, top + (int) (41 * scrollOffs)) for every offset,
     * at the strip's top and its foot (15 and 56 on the stonecutter, 13 and 54 on the loom), inside the track and the x of the strip
     * {@code mouseClicked} reads (119 to 131), so a press on the thumb drags it.
     */
    @Test
    void theThumbTravelsVanillasStripFromTopToFoot() {
        Object[][] screens = {{VanillaMarkShapes.STONECUTTER_TRACK, 15, 56}, {VanillaMarkShapes.LOOM_TRACK, 13, 54}};
        for (Object[] screen : screens) {
            Rect track = (Rect) screen[0];
            int top = (int) screen[1];
            assertEquals(new Rect(119, top, 12, 15), VanillaMarkShapes.thumb(track, 0f), "the thumb at the list's top");
            assertEquals(new Rect(119, (int) screen[2], 12, 15), VanillaMarkShapes.thumb(track, 1f), "the thumb at the list's foot");
            for (int step = 0; step <= 20; step++) {
                float offs = step / 20f;
                Rect thumb = VanillaMarkShapes.thumb(track, offs);
                assertEquals(new Rect(119, top + (int) (41.0F * offs), 12, 15), thumb, "the thumb where vanilla's scroller stands at " + offs);
                assertTrue(VanillaMarkShapes.within(thumb, track), "the thumb " + thumb + " stays on its track " + track);
                assertTrue(thumb.x() >= VanillaMarkShapes.SCROLL_STRIP_X && thumb.x() + thumb.width() <= VanillaMarkShapes.SCROLL_STRIP_X + 12,
                        "the thumb " + thumb + " lies across the strip mouseClicked reads, x 119 to 131");
            }
            assertEquals(track.y() + track.height(), VanillaMarkShapes.thumb(track, 1f).y() + VanillaMarkShapes.THUMB,
                    "the track ends where the thumb's travel does, so the thumb never hangs off it");
            assertTrue(VanillaMarkShapes.within(track, COMBINER_IMAGE), "the track " + track + " lies inside the image");
        }
    }

    /**
     * The stonecutter's 12 recipe cells and the loom's 16 pattern cells lie edge to edge over their list, filling it with no gap and no
     * pixel twice, each where vanilla's own maths puts it: the loom's on its click rects exactly, the stonecutter's a pixel under its
     * click rects (vanilla draws them there), so 17 of each cell's 18 rows answer a click on it.
     */
    @Test
    void theCellsTileTheirListAtVanillasClickPlaces() {
        List<Rect> recipes = new ArrayList<>();
        for (int index = 0; index < 12; index++) {
            Rect cell = VanillaMarkShapes.recipeCell(index);
            Rect click = VanillaMarkShapes.recipeClick(index);
            assertEquals(new Rect(52 + index % 4 * 16, 14 + index / 4 * 18, 16, 18), click, "StonecutterScreen.mouseClicked's rect for " + index);
            assertEquals(new Rect(click.x(), click.y() + 1, 16, 18), cell, "renderButtons draws the cell a pixel under its click rect");
            assertTrue(VanillaMarkShapes.within(cell, VanillaMarkShapes.STONECUTTER_LIST), "the cell " + cell + " lies in the list");
            recipes.add(cell);
        }
        Rect list = VanillaMarkShapes.STONECUTTER_LIST;
        assertEquals(list.width() * list.height(), pixels(recipes).size(), "the recipe cells fill the stonecutter's list");
        List<Rect> patterns = new ArrayList<>();
        for (int index = 0; index < 16; index++) {
            Rect cell = VanillaMarkShapes.patternCell(index);
            assertEquals(new Rect(60 + index % 4 * 14, 13 + index / 4 * 14, 14, 14), cell, "LoomScreen's draw and click rect for " + index);
            assertTrue(VanillaMarkShapes.within(cell, VanillaMarkShapes.LOOM_LIST), "the cell " + cell + " lies in the list");
            patterns.add(cell);
        }
        list = VanillaMarkShapes.LOOM_LIST;
        assertEquals(list.width() * list.height(), pixels(patterns).size(), "the pattern cells fill the loom's list");
    }

    /** The panes and the tracks keep inside the image, off the title and clear of every well, the result's too, and of each other. */
    @Test
    void theListsTracksAndPreviewKeepClearOfEveryWell() {
        Object[][] screens = {
                {STONECUTTER_SLOTS, VanillaMarkShapes.STONECUTTER_LIST, VanillaMarkShapes.STONECUTTER_TRACK, null, STONECUTTER_TITLE},
                {LOOM_SLOTS, VanillaMarkShapes.LOOM_LIST, VanillaMarkShapes.LOOM_TRACK, VanillaMarkShapes.LOOM_PREVIEW, LOOM_TITLE}};
        for (Object[] screen : screens) {
            List<Rect> wells = combinerWells((int[][]) screen[0]);
            List<Rect> parts = new ArrayList<>(List.of(VanillaMarkShapes.listPane((Rect) screen[1]), (Rect) screen[2]));
            if (screen[3] != null) {
                parts.add(VanillaMarkShapes.listPane((Rect) screen[3]));
            }
            pixels(parts);
            for (Rect part : parts) {
                assertTrue(VanillaMarkShapes.within(part, COMBINER_IMAGE), "the " + part + " lies inside the image");
                assertTrue(VanillaMarkShapes.clear(part, wells), "the " + part + " overlaps no well");
                assertFalse(VanillaMarkShapes.overlaps(part, (Rect) screen[4]), "the " + part + " keeps off the title");
            }
        }
        assertEquals(new Rect(138, 52, 26, 26), combinerWells(LOOM_SLOTS).get(combinerWells(LOOM_SLOTS).size() - 1),
                "the loom's result well is vanilla's error box (LoomScreen.renderBg: the result less 5, 26 x 26), so its refused mark fills it");
    }

    /**
     * A cell is its face and a 1 px seam on its right and bottom, sharing no pixel and leaving none out; the stonecutter's item (16 px from
     * the cell's second row) stands on the face and the seam's bottom row below it. The thumb's grip lies inside the thumb, centred.
     */
    @Test
    void aCellIsAFaceAndASeamAndTheGripSitsInTheThumb() {
        for (int[] size : new int[][] {{16, 18}, {14, 14}}) {
            Rect cell = new Rect(40, 30, size[0], size[1]);
            Rect face = VanillaMarkShapes.cellFace(cell.x(), cell.y(), cell.width(), cell.height());
            List<Rect> all = new ArrayList<>(VanillaMarkShapes.cellSeam(cell.x(), cell.y(), cell.width(), cell.height()));
            all.add(face);
            assertEquals(pixels(List.of(cell)), pixels(all), "the face and the seam make the " + size[0] + " x " + size[1] + " cell");
            assertEquals(new Rect(40, 30, size[0] - 1, size[1] - 1), face, "the seam is one pixel: the right column and the bottom row");
        }
        Rect item = new Rect(40, 31, 16, 16);
        assertTrue(item.y() + item.height() <= 30 + 18 - 1, "the stonecutter's item ends above the cell's seam row");
        Rect thumb = new Rect(119, 15, VanillaMarkShapes.SCROLL_STRIP, VanillaMarkShapes.THUMB);
        List<Rect> grip = VanillaMarkShapes.thumbGrip(thumb.x(), thumb.y());
        for (Rect line : grip) {
            assertTrue(VanillaMarkShapes.within(line, VanillaMarkShapes.inside(thumb)), "the grip's " + line + " lies inside the thumb's edge");
            assertEquals(thumb.x() + thumb.width() - (line.x() + line.width()), line.x() - thumb.x(), "the grip's " + line + " is centred");
        }
        assertEquals(3, pixels(grip).size() / VanillaMarkShapes.GRIP, "three grip lines");
    }

    /**
     * The loom's three ghost glyphs (the banner, the dye, the pattern) lie in their slot's 16 px item square, so they sit on its well, fill no
     * pixel twice and differ from each other; any other sprite gets none.
     */
    @Test
    void theLoomsGhostGlyphsSitInTheirSlotsAndDiffer() {
        Set<Set<Integer>> seen = new HashSet<>();
        String[] ghosts = {VanillaKitLayout.LOOM_BANNER_GHOST, VanillaKitLayout.LOOM_DYE_GHOST, VanillaKitLayout.LOOM_PATTERN_GHOST};
        for (int index = 0; index < ghosts.length; index++) {
            int[] slot = LOOM_SLOTS[index];
            List<Rect> glyph = VanillaMarkShapes.loomGhost(ghosts[index], slot[0], slot[1]);
            assertFalse(glyph.isEmpty(), ghosts[index] + " has a glyph");
            Set<Integer> filled = pixels(glyph);
            for (Rect part : glyph) {
                assertTrue(VanillaMarkShapes.within(part, new Rect(slot[0], slot[1], 16, 16)), "the glyph's " + part + " lies in its item square");
            }
            assertFalse(filled.contains((slot[0] + 8) * 1000 + slot[1] + 9) && filled.contains((slot[0] + 7) * 1000 + slot[1] + 9),
                    ghosts[index] + " is an outline, not a fill");
            assertTrue(seen.add(pixels(VanillaMarkShapes.loomGhost(ghosts[index], 0, 0))), ghosts[index] + " differs from the others");
        }
        assertTrue(VanillaMarkShapes.loomGhost("somemod:container/loom/banner_slot", 0, 0).isEmpty(), "a mod's sprite gets no glyph");
    }

    /** Only vanilla's cell and thumb sprites take the kit's look, each to its own; a mod's ids keep their art. */
    @Test
    void onlyVanillasCellAndThumbSpritesTakeTheKitsLook() {
        assertEquals(VanillaKitLayout.CELL_PLAIN, VanillaKitLayout.cellLook("minecraft:container/stonecutter/recipe"));
        assertEquals(VanillaKitLayout.CELL_HIGHLIGHTED, VanillaKitLayout.cellLook("minecraft:container/stonecutter/recipe_highlighted"));
        assertEquals(VanillaKitLayout.CELL_SELECTED, VanillaKitLayout.cellLook("minecraft:container/stonecutter/recipe_selected"));
        assertEquals(VanillaKitLayout.CELL_PLAIN, VanillaKitLayout.cellLook("minecraft:container/loom/pattern"));
        assertEquals(VanillaKitLayout.CELL_HIGHLIGHTED, VanillaKitLayout.cellLook("minecraft:container/loom/pattern_highlighted"));
        assertEquals(VanillaKitLayout.CELL_SELECTED, VanillaKitLayout.cellLook("minecraft:container/loom/pattern_selected"));
        assertEquals(-1, VanillaKitLayout.cellLook("somemod:container/stonecutter/recipe"), "a mod's cell keeps its art");
        assertEquals(1, VanillaKitLayout.thumbLive("minecraft:container/stonecutter/scroller"));
        assertEquals(0, VanillaKitLayout.thumbLive("minecraft:container/stonecutter/scroller_disabled"));
        assertEquals(1, VanillaKitLayout.thumbLive("minecraft:container/loom/scroller"));
        assertEquals(0, VanillaKitLayout.thumbLive("minecraft:container/loom/scroller_disabled"));
        assertEquals(-1, VanillaKitLayout.thumbLive("minecraft:container/loom/error"), "the error is not a thumb");
        assertTrue(VanillaKitLayout.ownTexture("somemod:textures/gui/container/loom.png", VanillaKitLayout.LOOM_TEXTURES));
        assertFalse(VanillaKitLayout.ownTexture("minecraft:textures/gui/container/stonecutter.png", VanillaKitLayout.STONECUTTER_TEXTURES));
    }

    /** A pane less its 1 px edge: what lies inside it. */
    private static Rect inner(Rect pane) {
        return new Rect(pane.x() + 1, pane.y() + 1, pane.width() - 2, pane.height() - 2);
    }

    /** {@code MerchantScreen}'s image. */
    private static final Rect MERCHANT_IMAGE = new Rect(0, 0, 276, 166);
    /** The trade screen's slots as {@code MerchantMenu} places them: the two payments and the result, then the player's 36 from 108, 84. */
    private static List<SlotSpot> merchantSlots() {
        List<SlotSpot> slots = new ArrayList<>(List.of(new SlotSpot(136, 37, true, false, false, true), new SlotSpot(162, 37, true, false, false, true),
                new SlotSpot(220, 37, true, false, false, true)));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                slots.add(new SlotSpot(108 + col * 18, 84 + row * 18, true, true, false, true));
            }
        }
        for (int col = 0; col < 9; col++) {
            slots.add(new SlotSpot(108 + col * 18, 142, true, true, false, true));
        }
        return slots;
    }

    /** The trade screen's wells and the result well round its result slot (220, 37). */
    private static List<Rect> merchantWells() {
        List<Rect> wells = new ArrayList<>(VanillaKitLayout.wells(merchantSlots(), MERCHANT_IMAGE.width(), MERCHANT_IMAGE.height()));
        wells.add(VanillaMarkShapes.resultWell(220, 37));
        return wells;
    }

    /**
     * The kit's thumb stands on the strip {@code mouseClicked} reads (x 94 to 100, y 18 to 158), a pixel in from each side, wherever vanilla's
     * {@code renderScroller} puts its sprite: at the top for no scroll, at 18 + 113 for the last, and at every step between, for lists of 8
     * to 40 trades; and on its track throughout, which ends where the thumb's travel does.
     */
    @Test
    void theTradeListsThumbStaysOnTheStripItsClicksRead() {
        Rect strip = VanillaMarkShapes.MERCHANT_STRIP;
        Rect track = VanillaMarkShapes.MERCHANT_TRACK;
        assertEquals(new Rect(94, 18, 6, 140), strip, "MerchantScreen.mouseClicked's strip: x 94 to 100, y 18 to 18 + 139 + 1");
        assertEquals(18, VanillaMarkShapes.merchantThumbTop(9, 0), "no scroll: the thumb at the top");
        for (int offers = 8; offers <= 40; offers++) {
            int last = offers - 7;
            assertEquals(18 + 113, VanillaMarkShapes.merchantThumbTop(offers, last), offers + " trades scrolled to the last: the thumb at the foot");
            for (int scrollOff = 0; scrollOff <= last; scrollOff++) {
                Rect thumb = VanillaMarkShapes.merchantThumb(94, VanillaMarkShapes.merchantThumbTop(offers, scrollOff));
                assertTrue(VanillaMarkShapes.within(thumb, track), "the thumb " + thumb + " stays on its track " + track);
                assertTrue(VanillaMarkShapes.within(thumb, strip) && thumb.x() > strip.x() && thumb.x() + thumb.width() < strip.x() + strip.width(),
                        "the thumb " + thumb + " lies a pixel inside the strip a press grabs");
            }
        }
        assertEquals(new Rect(95, 131, 4, 27), VanillaMarkShapes.merchantThumb(94, 131), "the thumb at the foot ends at 158, the strip's end");
        assertEquals(track.y() + track.height(), 131 + VanillaMarkShapes.MERCHANT_THUMB, "the track ends where the thumb's travel does");
        assertEquals(18, VanillaMarkShapes.merchantThumbTop(7, 0), "a list that fits: the disabled thumb at the top");
    }

    /**
     * The kit's panel covers the trade screen's 276 x 166 image exactly; the trade list's pane, the track and the big arrow lie inside it,
     * clear of every well (the result's too), of each other and of the labels; the arrow sits in the box vanilla's sold-out cross fills,
     * between the second payment's well and the result's; the seven buttons fill the list edge to edge; and each row's small arrow lies on
     * its button between the second payment's item and the result's.
     */
    @Test
    void theTradeScreensMarksKeepClearOfEveryWellAndLabel() {
        assertEquals(276, VanillaMarkShapes.MERCHANT_WIDTH);
        assertEquals(166, VanillaMarkShapes.MERCHANT_HEIGHT);
        assertEquals(MERCHANT_IMAGE, VanillaKitLayout.panelRect(VanillaMarkShapes.MERCHANT_WIDTH, VanillaMarkShapes.MERCHANT_HEIGHT),
                "the panel is the image, exactly");
        List<Rect> wells = merchantWells();
        Rect pane = VanillaMarkShapes.merchantPane();
        List<Rect> parts = List.of(pane, VanillaMarkShapes.MERCHANT_TRACK, VanillaMarkShapes.MERCHANT_ARROW);
        pixels(parts);
        // The labels: "Trades" centred on 53 and the trader's name centred on 187 at y 6, and "Inventory" at 107, 72.
        List<Rect> labels = List.of(new Rect(13, 6, 80, 8), new Rect(137, 6, 100, 8), new Rect(107, 72, 60, 8));
        for (Rect part : parts) {
            assertTrue(VanillaMarkShapes.within(part, MERCHANT_IMAGE), "the " + part + " lies inside the image");
            assertTrue(VanillaMarkShapes.clear(part, wells), "the " + part + " overlaps no well");
            for (Rect label : labels) {
                assertFalse(VanillaMarkShapes.overlaps(part, label), "the " + part + " keeps off the label at " + label);
            }
        }
        Rect error = VanillaMarkShapes.MERCHANT_ERROR;
        assertTrue(VanillaMarkShapes.within(VanillaMarkShapes.MERCHANT_ARROW, error), "the arrow lies in the sold-out cross's box");
        assertTrue(VanillaMarkShapes.clear(error, wells), "the cross's box " + error + " overlaps no well");
        List<Rect> buttons = new ArrayList<>();
        for (int row = 0; row < 7; row++) {
            Rect button = new Rect(5, 18 + row * 20, 88, 20);
            assertTrue(VanillaMarkShapes.within(button, VanillaMarkShapes.inside(pane)), "button " + row + " lies inside the pane's edge");
            buttons.add(button);
            // MerchantScreen.render: each row's items at topPos + 16 + 1 + 2, 20 px a row; its arrow 3 below that.
            int itemY = 16 + 1 + row * 20 + 2;
            List<Rect> arrow = VanillaMarkShapes.tradeArrow(60, itemY + 3);
            for (Rect piece : arrow) {
                assertTrue(VanillaMarkShapes.within(piece, button), "row " + row + "'s arrow " + piece + " lies on its button");
                assertTrue(piece.x() >= 40 + 16 && piece.x() + piece.width() <= 73, "row " + row + "'s arrow lies between the second payment and the result");
            }
            assertEquals(Set.of(), intersect(pixels(arrow), pixels(List.of(new Rect(10, itemY, 16, 16), new Rect(40, itemY, 16, 16)))),
                    "the arrow keeps off the payments' items");
        }
        Rect list = VanillaMarkShapes.MERCHANT_LIST;
        assertEquals(list.width() * list.height(), pixels(buttons).size(), "the seven buttons fill the list");
        assertTrue(VanillaMarkShapes.within(VanillaMarkShapes.MERCHANT_TRACK, VanillaMarkShapes.MERCHANT_STRIP), "the track lies on the click strip");
    }

    private static Set<Integer> intersect(Set<Integer> a, Set<Integer> b) {
        Set<Integer> both = new HashSet<>(a);
        both.retainAll(b);
        return both;
    }

    /** The horse screen's image, and its two labels' boxes: the animal's name from 8, 6 and "Inventory" from 8, 72, room for 100 px each. */
    private static final Rect HORSE_IMAGE = new Rect(0, 0, VanillaMarkShapes.HORSE_WIDTH, VanillaMarkShapes.HORSE_HEIGHT);
    private static final Rect HORSE_TITLE = new Rect(8, 6, 100, 8);
    private static final Rect HORSE_INVENTORY_LABEL = new Rect(8, 72, 100, 8);
    /** Where vanilla clips the animal ({@code renderEntityInInventoryFollowsMouse}: 26, 18 to 78, 70). */
    private static final Rect HORSE_CLIP = new Rect(26, 18, 52, 52);

    /**
     * The horse screen's panes (row n1203i-da-vkit-horse): the preview's pane frames vanilla's clip with a 1 px edge, inside the image, clear
     * of every well and both labels, for a horse, a donkey with its chest and a llama with its chest. The chest's pane stands only while the
     * animal carries a chest; its edge lies just outside the chest's wells (so they fill it), clear of every well and of the labels, inside
     * the image, and off the preview's clip, sharing at most the preview's edge.
     */
    @Test
    void theHorsePanesFrameThePreviewAndOnlyACarriedChest() {
        assertEquals(new Rect(HORSE_CLIP.x() - 1, HORSE_CLIP.y() - 1, HORSE_CLIP.width() + 2, HORSE_CLIP.height() + 2), VanillaMarkShapes.HORSE_PREVIEW,
                "the preview's pane is vanilla's clip and a 1 px edge");
        assertEquals(null, VanillaMarkShapes.horseChestPane(VanillaKitLayoutTest.horseSlots(true, true, 0, false)), "a horse carries no chest: no pane");
        assertEquals(null, VanillaMarkShapes.horseChestPane(VanillaKitLayoutTest.horseSlots(true, false, 0, false)), "nor a donkey with no chest");
        int[][] animals = {{1, 1, 0}, {1, 0, 5}, {0, 1, 3}, {0, 1, 1}};
        for (int[] animal : animals) {
            List<SlotSpot> slots = VanillaKitLayoutTest.horseSlots(animal[0] == 1, animal[1] == 1, animal[2], false);
            List<Rect> wells = VanillaKitLayout.wells(slots, HORSE_IMAGE.width(), HORSE_IMAGE.height());
            Rect preview = VanillaMarkShapes.HORSE_PREVIEW;
            assertTrue(VanillaMarkShapes.within(preview, HORSE_IMAGE), "the preview lies in the image");
            assertTrue(VanillaMarkShapes.clear(preview, wells), "the preview overlaps no well with " + animal[2] + " columns");
            assertFalse(VanillaMarkShapes.overlaps(preview, HORSE_TITLE) || VanillaMarkShapes.overlaps(preview, HORSE_INVENTORY_LABEL),
                    "the preview clears both labels");
            Rect chest = VanillaMarkShapes.horseChestPane(slots);
            if (animal[2] == 0) {
                assertEquals(null, chest, "no chest, no pane");
                continue;
            }
            assertEquals(new Rect(78, 16, animal[2] * 18 + 2, 56), chest, "the pane's edge just outside the chest's " + animal[2] + " columns of wells");
            assertTrue(VanillaMarkShapes.within(chest, HORSE_IMAGE), "the chest's pane lies in the image");
            List<Rect> edge = VanillaMarkShapes.edge(chest);
            assertTrue(VanillaMarkShapes.clearAll(edge, wells), "the chest's edge overlaps no well");
            for (Rect part : edge) {
                assertFalse(VanillaMarkShapes.overlaps(part, HORSE_TITLE) || VanillaMarkShapes.overlaps(part, HORSE_INVENTORY_LABEL), part + " clears the labels");
                assertFalse(VanillaMarkShapes.overlaps(part, HORSE_CLIP), part + " stays off the animal's clip");
            }
            for (Rect well : wells) {
                if (well.x() >= 79 && well.y() < 72) {
                    assertTrue(VanillaMarkShapes.within(well, VanillaMarkShapes.inside(chest)), well + " lies inside the chest's pane");
                }
            }
        }
    }

    /**
     * The horse screen's three hints (row n1203i-da-vkit-horse): each a drawing of its own, lying in its slot's 16 px item square a pixel
     * inside the 18 x 18 sprite place, centred on it within a pixel, an outline rather than a fill (under half the square drawn), sharing no
     * pixel; any other sprite gets none.
     */
    @Test
    void theHorseHintsSitCentredInTheirSlotsAndDiffer() {
        Set<Set<Integer>> seen = new HashSet<>();
        int[][] places = {{7, 17}, {7, 35}, {7, 35}};
        String[] hints = {VanillaKitLayout.HORSE_SADDLE, VanillaKitLayout.HORSE_ARMOR, VanillaKitLayout.HORSE_LLAMA_ARMOR};
        for (int index = 0; index < hints.length; index++) {
            int x = places[index][0];
            int y = places[index][1];
            List<Rect> glyph = VanillaMarkShapes.horseHint(hints[index], x, y);
            assertFalse(glyph.isEmpty(), hints[index] + " has a glyph");
            Set<Integer> filled = pixels(glyph);
            Rect item = new Rect(x + 1, y + 1, 16, 16);
            int left = Integer.MAX_VALUE;
            int top = Integer.MAX_VALUE;
            int right = Integer.MIN_VALUE;
            int bottom = Integer.MIN_VALUE;
            for (Rect part : glyph) {
                assertTrue(VanillaMarkShapes.within(part, item), "the glyph's " + part + " lies in its item square");
                assertTrue(VanillaMarkShapes.within(part, new Rect(x, y, 18, 18)), "the glyph's " + part + " lies in its 18 x 18 slot");
                left = Math.min(left, part.x());
                top = Math.min(top, part.y());
                right = Math.max(right, part.x() + part.width());
                bottom = Math.max(bottom, part.y() + part.height());
            }
            double centreX = (left + right) / 2.0;
            double centreY = (top + bottom) / 2.0;
            assertTrue(Math.abs(centreX - (x + 9)) < 1 && Math.abs(centreY - (y + 9)) < 1,
                    hints[index] + " is centred on its slot within a pixel: " + centreX + ", " + centreY + " for " + (x + 9) + ", " + (y + 9));
            assertTrue(filled.size() < 128, hints[index] + " is an outline, not a fill: " + filled.size() + " of 256");
            assertTrue(seen.add(pixels(VanillaMarkShapes.horseHint(hints[index], 0, 0))), hints[index] + " differs from the others");
        }
        assertTrue(VanillaMarkShapes.horseHint("somemod:container/horse/saddle_slot", 0, 0).isEmpty(), "a mod's sprite gets no glyph");
        assertTrue(VanillaMarkShapes.horseHint(VanillaKitLayout.HORSE_CHEST_SLOTS, 0, 0).isEmpty(), "the chest's grid is no hint");
    }

    /** {@code InventoryScreen}'s image. */
    private static final Rect INVENTORY_IMAGE = new Rect(0, 0, 176, 166);
    /** {@code InventoryMenu}'s result slot item, as vanilla places it. */
    private static final int INVENTORY_RESULT_X = 154;
    private static final int INVENTORY_RESULT_Y = 28;
    /** JEI's "Show all recipes" area on vanilla's inventory screen, in the image (JEI 19's vanilla plugin: 137, 29, 10 x 13). */
    private static final Rect JEI_INVENTORY_AREA = new Rect(137, 29, 10, 13);

    /**
     * {@code InventoryMenu}'s slots as vanilla places them: the result, the 2 x 2 grid at 98 + col x 18, 18 + row x 18, the four armour
     * slots at 8, 8 + i x 18, the player's 36 and the offhand at 77, 62.
     */
    private static List<SlotSpot> inventorySlots() {
        List<SlotSpot> slots = new ArrayList<>();
        slots.add(new SlotSpot(INVENTORY_RESULT_X, INVENTORY_RESULT_Y, true, false, false, false));
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 2; col++) {
                slots.add(new SlotSpot(98 + col * 18, 18 + row * 18, true, false, false, false));
            }
        }
        for (int armour = 0; armour < 4; armour++) {
            slots.add(new SlotSpot(8, 8 + armour * 18, true, true, false, false));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                slots.add(new SlotSpot(8 + col * 18, 84 + row * 18, true, true, false, false));
            }
        }
        for (int col = 0; col < 9; col++) {
            slots.add(new SlotSpot(8 + col * 18, 142, true, true, false, false));
        }
        slots.add(new SlotSpot(77, 62, true, true, false, false));
        return slots;
    }

    /** The inventory's wells and its result well, as {@code KitMarks.inventory} weighs its marks against them. */
    private static List<Rect> inventoryWells() {
        List<Rect> wells = new ArrayList<>(VanillaKitLayout.wells(inventorySlots(), INVENTORY_IMAGE.width(), INVENTORY_IMAGE.height()));
        wells.add(VanillaMarkShapes.resultWell(INVENTORY_RESULT_X, INVENTORY_RESULT_Y));
        return wells;
    }

    @Test
    void theInventorysModelPaneIsVanillasClipAndA1pxEdgeClearOfEveryWell() {
        Rect pane = VanillaMarkShapes.INVENTORY_MODEL;
        assertEquals(new Rect(26, 8, 49, 70), VanillaMarkShapes.inside(pane),
                "the pane's inside should be the clip renderEntityInInventoryFollowsMouse draws the player in (26, 8 to 75, 78)");
        assertTrue(VanillaMarkShapes.within(pane, INVENTORY_IMAGE), "the model's pane should lie inside the 176 x 166 image");
        List<Rect> wells = inventoryWells();
        assertEquals(47, wells.size(), "the inventory shows 46 wells (the result, the grid's 4, the armour's 4, the player's 36, the offhand) and the result well");
        assertTrue(VanillaMarkShapes.clear(pane, wells), "the model's pane should overlap no well: it stands between the armour and the offhand");
        assertTrue(VanillaMarkShapes.clear(new Rect(97, 6, 40, 8), List.of(pane)), "and clear of the title \"Crafting\" at 97, 6");
    }

    @Test
    void theInventorysArrowAndResultWellKeepToTheImageAndOffEveryWell() {
        Rect resultWell = VanillaMarkShapes.resultWell(INVENTORY_RESULT_X, INVENTORY_RESULT_Y);
        assertTrue(VanillaMarkShapes.within(resultWell, INVENTORY_IMAGE), "the result well should lie inside the image: " + resultWell);
        Rect arrow = VanillaMarkShapes.INVENTORY_ARROW;
        assertTrue(VanillaMarkShapes.clear(arrow, inventoryWells()), "the arrow should overlap no well, the result well included: " + arrow);
        assertTrue(VanillaMarkShapes.within(JEI_INVENTORY_AREA, arrow),
                "the arrow should cover JEI's inventory click area (137, 29, 10 x 13), so a hover over the mark still says \"Show all recipes\"");
        for (Rect part : VanillaMarkShapes.arrowRight(arrow)) {
            assertTrue(VanillaMarkShapes.within(part, arrow), "every part of the arrow should keep to its box: " + part);
        }
        assertEquals(1, arrow.height() % 2, "an odd height, so the tip sits on one middle row");
    }

    /** Vanilla's step between effect boxes ({@code EffectRenderingInventoryScreen.renderEffects}): 33, or 132 / (n - 1) past five. */
    private static int vanillaStep(int count) {
        return count > 5 ? 132 / (count - 1) : 33;
    }

    /** The boxes vanilla's {@code renderEffects} asks for beside a 176 x 166 image centred on a screen w x h, with no recipe book open. */
    private static List<Rect> vanillaColumn(int screenWidth, int screenHeight, int count) {
        int left = (screenWidth - 176) / 2;
        int top = (screenHeight - 166) / 2;
        int x = left + 176 + 2;
        boolean wide = screenWidth - x >= 120;
        return VanillaMarkShapes.effectBoxes(x, top, vanillaStep(count), count, wide);
    }

    @Test
    void anEffectBoxIsWideWhenVanillasFlagIsSet() {
        assertEquals(new Rect(10, 20, 120, 32), VanillaMarkShapes.effectBox(10, 20, true),
                "vanilla's isSmall means the wide box with the name beside the icon: 120 x 32");
        assertEquals(new Rect(10, 20, 32, 32), VanillaMarkShapes.effectBox(10, 20, false), "and the narrow box, the icon alone, without it: 32 x 32");
    }

    @Test
    void theEffectColumnStaysOnTheScreenFor0To8Effects() {
        // GUI scale 2 of an 854 x 480 window (room for the wide boxes), and a narrower screen that gives the narrow ones.
        for (int[] screen : new int[][] {{427, 240}, {340, 240}}) {
            Rect whole = new Rect(0, 0, screen[0], screen[1]);
            int imageBottom = (screen[1] - 166) / 2 + 166;
            for (int count : new int[] {0, 3, 8}) {
                List<Rect> boxes = vanillaColumn(screen[0], screen[1], count);
                assertEquals(count, boxes.size(), "a box per effect");
                for (Rect box : boxes) {
                    assertTrue(VanillaMarkShapes.within(box, whole), count + " effects on " + screen[0] + " x " + screen[1] + ": " + box + " leaves the screen");
                    assertTrue(box.y() + box.height() <= imageBottom, count + " effects: " + box + " reaches below the image");
                    assertTrue(box.x() >= (screen[0] - 176) / 2 + 176, count + " effects: " + box + " overlaps the image");
                }
            }
        }
        assertEquals(VanillaMarkShapes.EFFECT_NARROW, vanillaColumn(340, 240, 3).get(0).width(), "80 px beside the image: the narrow boxes");
        assertEquals(VanillaMarkShapes.EFFECT_WIDE, vanillaColumn(427, 240, 3).get(0).width(), "124 px beside the image: the wide boxes");
    }

    @Test
    void eightEffectsOverlapAndEachBoxIsSolid() {
        List<Rect> boxes = vanillaColumn(427, 240, 8);
        for (int index = 1; index < boxes.size(); index++) {
            assertTrue(boxes.get(index).y() > boxes.get(index - 1).y(), "each later box lower than the last, so it is drawn over it");
            assertTrue(VanillaMarkShapes.overlaps(boxes.get(index), boxes.get(index - 1)), "eight boxes 18 px apart overlap: " + boxes.get(index));
        }
        assertEquals(0xFF, KitMarks.EFFECT_FACE >>> 24, "the boxes' face should be solid, so an overlapped box's text never shows through the next");
        List<Rect> five = vanillaColumn(427, 240, 5);
        for (int index = 1; index < five.size(); index++) {
            assertFalse(VanillaMarkShapes.overlaps(five.get(index), five.get(index - 1)), "five boxes 33 px apart never overlap: " + five.get(index));
        }
    }

    /** {@code BookViewScreen}'s 192 x 192 image; vanilla draws it at y 2, so a screen y in its {@code render} is the image's y plus 2. */
    private static final Rect BOOK_IMAGE = new Rect(0, 0, 192, 192);
    private static final int BOOK_TOP = 2;

    /** A rectangle less {@code by} on every side. */
    private static Rect shrunk(Rect rect, int by) {
        return new Rect(rect.x() + by, rect.y() + by, rect.width() - 2 * by, rect.height() - 2 * by);
    }

    /**
     * The lectern's panel (row n1203i-da-vkit-lectern) covers what vanilla's own sums put on the page, inside its thin frame: the indicator's
     * line (screen y 18, ending at x 192 - 44), all fourteen lines (x 36, screen y 32 + l * 9, 114 wide) and both arrows; and it stays in
     * the book's image, clear of the Done and Take Book buttons at screen y 196.
     */
    @Test
    void theBookPanelCoversThePageTextAndBothArrows() {
        Rect panel = VanillaMarkShapes.bookPanel();
        Rect inside = shrunk(panel, Kit.THIN_BORDER);
        assertTrue(VanillaMarkShapes.within(panel, BOOK_IMAGE), "the panel stays in the book's image: " + panel);
        assertTrue(panel.y() + panel.height() + BOOK_TOP <= 196, "the panel ends above the buttons at screen y 196: " + panel);
        Rect indicator = new Rect(36, 18 - BOOK_TOP, 192 - 44 - 36, 9);
        assertTrue(VanillaMarkShapes.within(indicator, VanillaMarkShapes.BOOK_TEXT), "the page indicator's line is the page text's first");
        assertTrue(VanillaMarkShapes.within(indicator, inside), "the page indicator stands inside the panel's frame");
        for (int line = 0; line < 128 / 9; line++) {
            Rect text = new Rect(36, 32 + line * 9 - BOOK_TOP, 114, 9);
            assertTrue(VanillaMarkShapes.within(text, VanillaMarkShapes.BOOK_TEXT), "line " + line + " is in the page text: " + text);
            assertTrue(VanillaMarkShapes.within(text, inside), "line " + line + " stands inside the panel's frame: " + text);
            assertFalse(VanillaMarkShapes.overlaps(text, VanillaMarkShapes.BOOK_BACK) || VanillaMarkShapes.overlaps(text, VanillaMarkShapes.BOOK_FORWARD),
                    "line " + line + " is clear of the arrows");
        }
        // BookViewScreen.createPageControlButtons: the arrows at x 43 and 116 of the image, screen y 159, 23 x 13.
        assertEquals(new Rect(43, 159 - BOOK_TOP, 23, 13), VanillaMarkShapes.BOOK_BACK);
        assertEquals(new Rect(116, 159 - BOOK_TOP, 23, 13), VanillaMarkShapes.BOOK_FORWARD);
        for (Rect arrow : List.of(VanillaMarkShapes.BOOK_BACK, VanillaMarkShapes.BOOK_FORWARD)) {
            assertTrue(VanillaMarkShapes.within(arrow, inside), "the arrow " + arrow + " stands inside the panel's frame");
        }
    }

    /**
     * A page arrow's glyph lies inside its 23 x 13 button, clear of the button's 1 px edge, as one shape with no overlap; it points the way
     * the page turns (its tip on the middle row at the right for forward, at the left for back); and back is forward mirrored.
     */
    @Test
    void aPageArrowsGlyphLiesInsideItsButtonAndPointsItsWay() {
        int x = 43;
        int y = 157;
        Rect button = new Rect(x, y, VanillaMarkShapes.PAGE_ARROW_WIDTH, VanillaMarkShapes.PAGE_ARROW_HEIGHT);
        Rect inside = shrunk(button, 1);
        Set<Integer> forward = pixels(VanillaMarkShapes.pageGlyph(x, y, true));
        Set<Integer> back = pixels(VanillaMarkShapes.pageGlyph(x, y, false));
        for (boolean way : new boolean[] {true, false}) {
            for (Rect rect : VanillaMarkShapes.pageGlyph(x, y, way)) {
                assertTrue(VanillaMarkShapes.within(rect, inside), (way ? "forward" : "back") + "'s " + rect + " leaves the button's inside");
            }
        }
        int left = x + (VanillaMarkShapes.PAGE_ARROW_WIDTH - VanillaMarkShapes.PAGE_GLYPH_WIDTH) / 2;
        int right = left + VanillaMarkShapes.PAGE_GLYPH_WIDTH - 1;
        int middle = y + VanillaMarkShapes.PAGE_ARROW_HEIGHT / 2;
        assertTrue(forward.contains(right * 1000 + middle) && !forward.contains(right * 1000 + middle - 1), "forward's tip is at its right");
        assertTrue(back.contains(left * 1000 + middle) && !back.contains(left * 1000 + middle - 1), "back's tip is at its left");
        Set<Integer> mirrored = new HashSet<>();
        for (int pixel : forward) {
            mirrored.add((left + right - pixel / 1000) * 1000 + pixel % 1000);
        }
        assertEquals(mirrored, back, "back is forward mirrored");
    }

    /** {@code CreativeModeInventoryScreen}'s image. */
    private static final Rect CREATIVE_IMAGE = new Rect(0, 0, VanillaMarkShapes.CREATIVE_WIDTH, VanillaMarkShapes.CREATIVE_HEIGHT);

    /**
     * Every kit tab, open or closed, on either row, in each of vanilla's seven columns ({@code getTabX}: 27 px apart): it lies wholly outside
     * the image (above y 0 or from 136 down), so the see-through panel drawn over the closed tabs never shows one through it, and inside the
     * box a click picks that tab in ({@code checkTabClicked}: 26 x 32 from 32 above the top, or from the foot); the open tab meets the panel's
     * edge and the closed ones stop a pixel short of it.
     */
    @Test
    void theCreativeTabsLieOutsideThePanelAndInsideTheirClickBoxes() {
        for (int column = 0; column < 7; column++) {
            int x = 27 * column;
            for (boolean top : new boolean[] {true, false}) {
                for (boolean open : new boolean[] {true, false}) {
                    int look = (top ? VanillaKitLayout.TAB_TOP : 0) | (open ? VanillaKitLayout.TAB_SELECTED : 0);
                    // renderTabButton's sprite place, in the image: 28 above the top, or 4 above the foot.
                    int spriteY = top ? -28 : CREATIVE_IMAGE.height() - 4;
                    Rect tab = VanillaMarkShapes.creativeTab(x, spriteY, look);
                    String what = (open ? "the open " : "a closed ") + (top ? "top" : "bottom") + " tab in column " + column;
                    assertFalse(VanillaMarkShapes.overlaps(tab, CREATIVE_IMAGE), what + " should lie outside the image: " + tab);
                    Rect click = new Rect(x, top ? -32 : CREATIVE_IMAGE.height(), 26, 32);
                    assertTrue(VanillaMarkShapes.within(tab, click), what + " should lie inside the box a click picks it in: " + tab);
                    int gap = top ? -(tab.y() + tab.height()) : tab.y() - CREATIVE_IMAGE.height();
                    assertEquals(open ? 0 : VanillaMarkShapes.TAB_GAP, gap, what + " should " + (open ? "meet" : "stop short of") + " the panel's edge");
                    assertTrue(tab.height() >= 16 + 4, what + " should hold vanilla's 16 px icon with room round it");
                    for (Rect edge : VanillaMarkShapes.tabEdge(tab, look)) {
                        assertTrue(VanillaMarkShapes.within(edge, tab), what + "'s edge should lie on the tab: " + edge);
                    }
                }
            }
        }
    }

    /** The open tab's edge leaves its side on the panel open, so its face runs into the panel's rim; a closed tab is edged all round. */
    @Test
    void theOpenTabIsOpenOnThePanelsSideOnly() {
        int topLook = VanillaKitLayout.TAB_TOP | VanillaKitLayout.TAB_SELECTED;
        Rect top = VanillaMarkShapes.creativeTab(0, -28, topLook);
        Rect panelRow = new Rect(top.x() + 1, top.y() + top.height() - 1, top.width() - 2, 1);
        assertTrue(VanillaMarkShapes.clear(panelRow, VanillaMarkShapes.tabEdge(top, topLook)), "the open top tab's foot should have no edge");
        assertFalse(VanillaMarkShapes.clear(new Rect(top.x() + 1, top.y(), top.width() - 2, 1), VanillaMarkShapes.tabEdge(top, topLook)),
                "but its top should");
        int bottomLook = VanillaKitLayout.TAB_SELECTED;
        Rect bottom = VanillaMarkShapes.creativeTab(0, 132, bottomLook);
        assertTrue(VanillaMarkShapes.clear(new Rect(bottom.x() + 1, bottom.y(), bottom.width() - 2, 1),
                VanillaMarkShapes.tabEdge(bottom, bottomLook)), "the open bottom tab's top should have no edge");
        Rect closed = VanillaMarkShapes.creativeTab(0, -28, VanillaKitLayout.TAB_TOP);
        assertEquals(VanillaMarkShapes.edge(closed), VanillaMarkShapes.tabEdge(closed, VanillaKitLayout.TAB_TOP), "a closed tab is edged all round");
    }

    /** Vanilla's sprite ids give each tab's look, and an id that is not one of vanilla's 28 tabs keeps its art. */
    @Test
    void aCreativeTabsLookIsReadFromVanillasSpriteId() {
        String base = "minecraft:container/creative_inventory/tab_";
        assertEquals(VanillaKitLayout.TAB_TOP | VanillaKitLayout.TAB_SELECTED, VanillaKitLayout.creativeTabLook(base + "top_selected_1"));
        assertEquals(VanillaKitLayout.TAB_TOP, VanillaKitLayout.creativeTabLook(base + "top_unselected_7"));
        assertEquals(VanillaKitLayout.TAB_SELECTED, VanillaKitLayout.creativeTabLook(base + "bottom_selected_4"));
        assertEquals(0, VanillaKitLayout.creativeTabLook(base + "bottom_unselected_2"));
        for (String other : List.of(base + "top_selected_8", base + "side_selected_1", base + "top_chosen_1", "create:container/tab_top_selected_1",
                "minecraft:container/creative_inventory/scroller")) {
            assertEquals(-1, VanillaKitLayout.creativeTabLook(other), other + " is not one of vanilla's tabs");
        }
    }

    /**
     * The scroll strip's track and the thumb at every point of its travel lie in the strip a press grabs ({@code insideScrollbar}: x 175 to
     * 188, y 18 to 129), inside the image and clear of the item grid's wells.
     */
    @Test
    void theCreativeThumbAndTrackStayInVanillasScrollStrip() {
        Rect track = VanillaMarkShapes.CREATIVE_TRACK;
        assertEquals(new Rect(175, 18, 14, 112), VanillaMarkShapes.CREATIVE_SCROLL_CLICK, "vanilla's insideScrollbar strip");
        assertTrue(VanillaMarkShapes.within(track, VanillaMarkShapes.CREATIVE_SCROLL_CLICK), "the track should lie in the strip a press grabs");
        assertTrue(VanillaMarkShapes.within(track, CREATIVE_IMAGE), "and in the image");
        for (float offs : new float[] {0f, 0.25f, 0.5f, 0.999f, 1f}) {
            Rect thumb = VanillaMarkShapes.creativeThumb(offs);
            assertTrue(VanillaMarkShapes.within(thumb, track), "the thumb at " + offs + " should lie on the track: " + thumb);
            assertTrue(thumb.x() >= 175 && thumb.x() + thumb.width() - 1 <= 188, "the thumb at " + offs + " should lie in x 175 to 188");
        }
        assertEquals(18 + 95, VanillaMarkShapes.creativeThumb(1f).y(), "vanilla's thumb runs 95 px: its track (112) less 17");
        assertTrue(VanillaMarkShapes.clear(track, VanillaKitLayout.wells(creativeItemSlots(), CREATIVE_IMAGE.width(), CREATIVE_IMAGE.height())),
                "the track should overlap no well of the item grid or the hotbar");
    }

    /** The search face stands where vanilla's field does, round the box's text, inside the image and clear of every well and the track. */
    @Test
    void theSearchFaceIsVanillasFieldRoundTheBox() {
        Rect box = VanillaMarkShapes.CREATIVE_SEARCH_BOX;
        Rect face = VanillaMarkShapes.searchFace(box.x(), box.y(), box.width(), box.height());
        assertEquals(new Rect(80, 4, 90, 11), face, "vanilla's field stands at 80, 4, 90 x 11");
        assertTrue(VanillaMarkShapes.within(new Rect(box.x(), box.y(), box.width() - 2, 8), VanillaMarkShapes.inside(face)),
                "the box's 8 px line of text should sit inside the face's edge, as on vanilla's field");
        assertTrue(VanillaMarkShapes.within(face, CREATIVE_IMAGE), "the face should lie inside the image");
        List<Rect> wells = VanillaKitLayout.wells(creativeItemSlots(), CREATIVE_IMAGE.width(), CREATIVE_IMAGE.height());
        assertTrue(VanillaMarkShapes.clear(face, wells), "the face should overlap no well");
        assertTrue(VanillaMarkShapes.clear(face, List.of(VanillaMarkShapes.CREATIVE_TRACK)), "nor the scroll track");
        Rect wide = VanillaMarkShapes.searchFace(box.x(), box.y(), 60, box.height());
        assertEquals(face.x(), wide.x(), "a tab's own search width keeps the face's left");
        assertEquals(61, wide.width(), "and sets its width round the box: 1 px past it, 2 before");
    }

    /**
     * The survival inventory tab: a well at each of its 42 shown slots inside the image (the armour's 4, the offhand, the inventory's 27,
     * the hotbar's 9 and the bin), none for the five crafting wrappers vanilla parks at -2000; the model's pane is vanilla's clip and a 1 px
     * edge, clear of every well; the bin's cross lies inside the bin's item square.
     */
    @Test
    void theCreativeInventoryTabsPaneAndBinKeepToTheirPlaces() {
        List<SlotSpot> slots = new ArrayList<>();
        for (int crafting = 0; crafting < 5; crafting++) {
            slots.add(new SlotSpot(-2000, -2000, true, crafting > 0, false, false));
        }
        for (int armour = 0; armour < 4; armour++) {
            slots.add(new SlotSpot(54 + armour / 2 * 54, 6 + armour % 2 * 27, true, true, false, false));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                slots.add(new SlotSpot(9 + col * 18, 54 + row * 18, true, true, false, true));
            }
        }
        for (int col = 0; col < 9; col++) {
            slots.add(new SlotSpot(9 + col * 18, 112, true, true, false, true));
        }
        slots.add(new SlotSpot(35, 20, true, true, false, false));
        slots.add(new SlotSpot(173, 112, true, false, false, false));
        List<Rect> wells = VanillaKitLayout.wells(slots, CREATIVE_IMAGE.width(), CREATIVE_IMAGE.height());
        assertEquals(42, wells.size(), "42 wells, none for the crafting wrappers at -2000");
        for (Rect well : wells) {
            assertTrue(VanillaMarkShapes.within(well, CREATIVE_IMAGE), "every well should lie inside the image: " + well);
        }
        Rect pane = VanillaMarkShapes.CREATIVE_MODEL;
        assertEquals(new Rect(73, 6, 32, 43), VanillaMarkShapes.inside(pane), "the pane's inside is the clip the player is drawn in (73, 6 to 105, 49)");
        assertTrue(VanillaMarkShapes.within(pane, CREATIVE_IMAGE), "the pane should lie inside the image");
        assertTrue(VanillaMarkShapes.clear(pane, wells), "the pane should overlap no well: it stands between the armour's two columns");
        Rect binItem = new Rect(173, 112, 16, 16);
        for (Rect stroke : VanillaMarkShapes.binCross(173, 112)) {
            assertTrue(VanillaMarkShapes.within(stroke, binItem), "the bin's cross should lie in the bin's item square: " + stroke);
        }
    }

    /** An item tab's slots: the 9 x 5 grid from 9, 18 and the hotbar at 9, 112. */
    private static List<SlotSpot> creativeItemSlots() {
        List<SlotSpot> slots = new ArrayList<>();
        for (int row = 0; row < 5; row++) {
            for (int col = 0; col < 9; col++) {
                slots.add(new SlotSpot(9 + col * 18, 18 + row * 18, true, false, false, true));
            }
        }
        for (int col = 0; col < 9; col++) {
            slots.add(new SlotSpot(9 + col * 18, 112, true, true, false, true));
        }
        return slots;
    }
}
