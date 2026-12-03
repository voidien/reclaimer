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
        assertEquals(Kit.CAUTION, StationAnchorScreen.barColour(240, 1000, 0.25), "under a quarter, at the default share");
        assertEquals(Kit.CYAN, StationAnchorScreen.barColour(240, 1000, 0.1), "a world whose config warns at a tenth is not low at 24%");
        assertEquals(Kit.CAUTION, StationAnchorScreen.barColour(400, 1000, 0.5), "a world whose config warns at half is low at 40%");
        assertEquals(Kit.CYAN, StationAnchorScreen.barColour(1, 1000, 0.0), "0 never warns, so the bar is never amber");
        assertEquals(Kit.CAUTION, StationAnchorScreen.barColour(150, 1000, 0.25), "at 15%, amber under the Anchor's own share, though other machines' bars stay cyan to a fifth");
        assertEquals(Kit.CRITICAL, StationAnchorScreen.barColour(0, 1000, 0.25));
    }

    @Test
    void theStripMarksWhatIsWrongAndDimsWhatIsChosen() {
        assertEquals(StatusStrip.RUNNING, StationAnchorScreen.stripState(AnchorRules.HOLDING, 900, 1000, 0.25));
        assertEquals(StatusStrip.WARNING, StationAnchorScreen.stripState(AnchorRules.HOLDING, 240, 1000, 0.25), "holding on little: amber, with the toast's share");
        assertEquals(StatusStrip.RUNNING, StationAnchorScreen.stripState(AnchorRules.HOLDING, 240, 1000, 0.1), "a config that warns at a tenth");
        assertEquals(StatusStrip.STOPPED, StationAnchorScreen.stripState(AnchorRules.EMPTY, 0, 1000, 0.25));
        assertEquals(StatusStrip.WARNING, StationAnchorScreen.stripState(AnchorRules.NOT_ITS_STATION, 900, 1000, 0.25), "an Anchor that can't hold its vessel is amber, not dim");
        assertEquals(StatusStrip.OFF, StationAnchorScreen.stripState(AnchorRules.SWITCHED_OFF, 900, 1000, 0.25), "switched off is the player's choice");
        assertEquals(StatusStrip.OFF, StationAnchorScreen.stripState(AnchorRules.NOT_A_STATION, 900, 1000, 0.25));
        assertEquals(StatusStrip.OFF, StationAnchorScreen.stripState(AnchorRules.SWITCHED_OFF, 10, 1000, 0.25), "a low reserve does not hold, so it warns of nothing");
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

    @Test
    void theUseLineCountsWhatHoldingAgainstAPullCostsInTheTimeLeft() {
        String key = "screen.void_reclaimer.station_anchor.";
        // 20,000 FE at an upkeep share of 10 and 13 more for stops: 43 s, where the upkeep alone gives 100.
        net.minecraft.network.chat.Component pulled = StationAnchorScreen.use(AnchorRules.HOLDING, 20_000, 10, 13);
        assertEquals(net.minecraft.network.chat.Component.translatable(key + "use_pulled", 10, 13, StationAnchorScreen.lasts(43)), pulled);
        assertEquals(net.minecraft.network.chat.Component.translatable(key + "use", 10, StationAnchorScreen.lasts(100)),
                StationAnchorScreen.use(AnchorRules.HOLDING, 20_000, 10, 0), "no stops: the upkeep's line as before");
        assertEquals(net.minecraft.network.chat.Component.translatable(key + "free"), StationAnchorScreen.use(AnchorRules.HOLDING, 20_000, 0, 0));
        assertEquals(net.minecraft.network.chat.Component.translatable(key + "use_pulled", 0, 5, StationAnchorScreen.lasts(200)),
                StationAnchorScreen.use(AnchorRules.HOLDING, 20_000, 0, 5), "stops alone drain a hold whose upkeep is free");
        assertEquals(null, StationAnchorScreen.use(AnchorRules.SWITCHED_OFF, 20_000, 10, 13), "no use line while it does not hold");
    }
}
