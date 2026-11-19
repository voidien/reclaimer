package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.station.AnchorRules;
import com.voidreclaimer.station.StationAnchorMenu;
import org.junit.jupiter.api.Test;

class StationAnchorScreenTest {
    @Test
    void theBarTurnsAmberUnderTheShareTheServerWarnsAt() {
        assertEquals(Kit.CAUTION, StationAnchorScreen.colour(AnchorRules.HOLDING, 240, 1000, 0.25), "under a quarter, at the default share");
        assertEquals(Kit.OK, StationAnchorScreen.colour(AnchorRules.HOLDING, 240, 1000, 0.1), "a world whose config warns at a tenth is not low at 24%");
        assertEquals(Kit.CAUTION, StationAnchorScreen.colour(AnchorRules.HOLDING, 400, 1000, 0.5), "a world whose config warns at half is low at 40%");
        assertEquals(Kit.OK, StationAnchorScreen.colour(AnchorRules.HOLDING, 1, 1000, 0.0), "0 never warns, so the bar is never amber");
        assertEquals(Kit.CRITICAL, StationAnchorScreen.colour(AnchorRules.EMPTY, 0, 1000, 0.25));
        assertEquals(Kit.CAUTION, StationAnchorScreen.colour(AnchorRules.NOT_ITS_STATION, 0, 1000, 0.25), "an Anchor that can't hold its vessel is amber, not dim");
        assertEquals(Kit.DIM, StationAnchorScreen.colour(AnchorRules.NOT_A_STATION, 0, 1000, 0.25));
    }

    @Test
    void theShareTravelsInWholeThousandths() {
        assertEquals(250, StationAnchorMenu.thousandths(0.25));
        assertEquals(0, StationAnchorMenu.thousandths(0.0));
        assertEquals(1000, StationAnchorMenu.thousandths(1.0));
        assertEquals(2, StationAnchorMenu.thousandths(0.0016), "rounded, not cut");
        assertEquals(1000, StationAnchorMenu.thousandths(2.0), "held to 1");
    }

    @Test
    void aCutNameShowsWholeOnlyUnderTheMouseAndOnlyWhenCut() {
        // A name at 8, 6 cut to 100 of its 180 pixels.
        assertTrue(StationAnchorScreen.overCutName(8, 6, 8, 6, 100, 180));
        assertTrue(StationAnchorScreen.overCutName(107, 14, 8, 6, 100, 180), "the last pixel of the line under it");
        assertFalse(StationAnchorScreen.overCutName(108, 6, 8, 6, 100, 180), "right of the cut name, over the switch");
        assertFalse(StationAnchorScreen.overCutName(50, 15, 8, 6, 100, 180), "under the line");
        assertFalse(StationAnchorScreen.overCutName(50, 6, 8, 6, 100, 100), "a name shown whole has nothing more to show");
    }
}
