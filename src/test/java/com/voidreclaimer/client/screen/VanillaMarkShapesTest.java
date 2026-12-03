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
}
