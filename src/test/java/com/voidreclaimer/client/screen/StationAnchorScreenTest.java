package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
    }

    @Test
    void theShareTravelsInWholeThousandths() {
        assertEquals(250, StationAnchorMenu.thousandths(0.25));
        assertEquals(0, StationAnchorMenu.thousandths(0.0));
        assertEquals(1000, StationAnchorMenu.thousandths(1.0));
        assertEquals(2, StationAnchorMenu.thousandths(0.0016), "rounded, not cut");
        assertEquals(1000, StationAnchorMenu.thousandths(2.0), "held to 1");
    }
}
