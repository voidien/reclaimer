package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The Replicator's recipe view (the UI redo, step 6, row n1202k-ui-production): three zones when the window allows, the two columns else. */
class ProductionLayoutTest {
    @Test
    void theTwoColumnsKeepTheirPlacesFromBeforeTheRedo() {
        ProductionLayout two = ProductionLayout.twoColumns();
        assertFalse(two.wide());
        assertEquals(320, two.panelWidth());
        assertEquals(6, two.listX());
        assertEquals(38, two.listTop());
        assertEquals(190, two.listWidth());
        assertEquals(5, two.rows());
        assertEquals(6, two.detailX());
        assertEquals(38 + 5 * 22 + 4, two.detailTop());
        assertEquals(190, two.detailWidth());
        assertEquals(204, two.rightX());
        assertEquals(110, two.rightWidth());
        assertEquals(101, two.searchX());
        assertEquals(98, two.searchWidth());
        assertEquals(ProductionLayout.HEIGHT - 21, two.searchY());
        assertEquals(two.detailTop() - 4, two.listBottom(), "the detail pane sits under the list, as before");
    }

    @Test
    void threeZonesOnlyWhereARecipeViewerStillHasRoomBesideThePanel() {
        // 1280 x 720 at GUI scale 3 is 426 wide: the two columns, so JEI keeps its list. At GUI scale 2, or 1920 x 1080 at 3, 640.
        assertFalse(ProductionLayout.of(426, 240).wide());
        assertFalse(ProductionLayout.of(579, 360).wide());
        assertTrue(ProductionLayout.of(580, 360).wide());
        assertTrue(ProductionLayout.of(640, 360).wide());
        ProductionLayout three = ProductionLayout.threeZones();
        assertTrue((640 - three.panelWidth()) / 2 >= ProductionLayout.VIEWER_ROOM - 30, "room beside the panel at 640");
    }

    @Test
    void theThreeZonesSitSideBySideInsideThePanel() {
        ProductionLayout three = ProductionLayout.threeZones();
        int listRight = three.listX() + three.listWidth();
        int detailRight = three.detailX() + three.detailWidth();
        int right = three.rightX() + three.rightWidth();
        assertTrue(three.listX() >= 6 && listRight + three.barGap() <= three.detailX(), "the list and its bar, then the detail");
        assertTrue(detailRight < three.rightX(), "the detail, then the queue and output");
        assertTrue(right <= three.panelWidth() - 6, "the right column ends inside the panel: " + right);
        assertEquals(three.detailTop(), three.searchY(), "the search sits over the list, level with the detail's top");
        assertTrue(three.searchY() + 12 < three.listTop(), "the search clears the first row");
        assertTrue(three.rows() >= 7, "a longer list than the two columns' five: " + three.rows());
        assertTrue(three.listBottom() <= ProductionLayout.PANES_BOTTOM, "the rows end above the buttons");
        assertTrue(three.rightWidth() >= 5 * 18 + 8, "five output slots fit across the right column");
        assertTrue(three.rightWidth() >= ProductionLayout.twoColumns().rightWidth(),
                "the queue and output are no narrower than in the two columns: " + three.rightWidth());
    }

    @Test
    void replicateAndTheDustSwitchShareTheirZonesBottomWithoutTouching() {
        for (ProductionLayout layout : new ProductionLayout[] {ProductionLayout.twoColumns(), ProductionLayout.threeZones()}) {
            int replicateRight = layout.replicateX() + layout.replicateWidth();
            assertTrue(replicateRight < layout.dustX(), "Replicate, a gap, then Dust only");
            int zoneRight = layout.wide() ? layout.detailX() + layout.detailWidth() : layout.searchX();
            assertTrue(layout.dustX() + layout.dustWidth() <= zoneRight, "Dust only stays in its zone, clear of what is right of it");
        }
    }

    @Test
    void shiftOrTheSwitchPaysTheDustAlone() {
        // The hint under a two-price design says both do it: "Dust only, or Shift-click Replicate, pays dust alone."
        assertTrue(ProductionLayout.paysDustAlone(true, false));
        assertTrue(ProductionLayout.paysDustAlone(false, true));
        assertTrue(ProductionLayout.paysDustAlone(true, true));
        assertFalse(ProductionLayout.paysDustAlone(false, false));
    }
}
