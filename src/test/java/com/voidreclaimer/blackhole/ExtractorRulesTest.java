package com.voidreclaimer.blackhole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.blackhole.VesselStanding.Standing;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The Matter Extractor's rules: depth, standing, power and sharing, and the fraction of a roll carried from pass to pass. */
class ExtractorRulesTest {
    private static final ResourceLocation METALLIC = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "metallic");
    private static final ResourceLocation ICE = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ice");

    @Test
    void nothingAtTheWorkingBandRisingOnAOneAndAHalfPowerToAllAtTheInnerBand() {
        assertEquals(0.0, ExtractorRules.depthShare(10.0, 2.0, 10.0), "at the working band");
        assertEquals(0.0, ExtractorRules.depthShare(14.0, 2.0, 10.0), "beyond it");
        assertEquals(1.0, ExtractorRules.depthShare(2.0, 2.0, 10.0), "at the inner band's edge");
        assertEquals(1.0, ExtractorRules.depthShare(1.2, 2.0, 10.0), "inside the inner band it earns no more");
        assertEquals(Math.pow(0.5, 1.5), ExtractorRules.depthShare(6.0, 2.0, 10.0), 1e-12, "half way in");
        double last = -1.0;
        for (double depth = 10.0; depth >= 2.0; depth -= 0.25) {
            double share = ExtractorRules.depthShare(depth, 2.0, 10.0);
            assertTrue(share > last || share == 0.0 && last == -1.0, "it rises the deeper it works, at " + depth);
            last = share;
        }
        assertTrue(ExtractorRules.depthShare(3.0, 2.0, 10.0) - ExtractorRules.depthShare(4.0, 2.0, 10.0)
                > ExtractorRules.depthShare(8.0, 2.0, 10.0) - ExtractorRules.depthShare(9.0, 2.0, 10.0), "the last radii pay most");
    }

    @Test
    void aBandOfNoWidthOrADepthNotANumberEarnsNothing() {
        assertEquals(0.0, ExtractorRules.depthShare(5.0, 10.0, 10.0));
        assertEquals(0.0, ExtractorRules.depthShare(Double.NaN, 2.0, 10.0));
    }

    @Test
    void anOrbitEarnsItsShareAHeldStationItsAndNeitherNothing() {
        assertEquals(2.0, ExtractorRules.standingShare(Standing.ORBIT, 2.0, 1.0));
        assertEquals(1.0, ExtractorRules.standingShare(Standing.HELD, 2.0, 1.0));
        assertEquals(0.0, ExtractorRules.standingShare(Standing.NONE, 2.0, 1.0));
        assertEquals(0.0, ExtractorRules.standingShare(Standing.HELD, 2.0, -1.0), "a share under nothing is nothing");
    }

    @Test
    void unpoweredItStopsAndPartPoweredItRunsAtThatShare() {
        assertEquals(0.0, ExtractorRules.powerShare(0, 4_000));
        assertEquals(0.25, ExtractorRules.powerShare(1_000, 4_000));
        assertEquals(1.0, ExtractorRules.powerShare(100_000, 4_000), "more than it wants is all it wants");
        assertEquals(1.0, ExtractorRules.powerShare(0, 0), "wanting none it has all");
        assertEquals(0.0, ExtractorRules.powerShare(-5, 4_000));
    }

    @Test
    void extractorsOnTheSameBlackHoleShareItsYield() {
        assertEquals(2.0, ExtractorRules.share(1.0, 2.0, 1.0, 1));
        assertEquals(1.0, ExtractorRules.share(1.0, 2.0, 1.0, 2), "two on the hole earn half each");
        assertEquals(0.25, ExtractorRules.share(0.5, 1.0, 0.5, 1));
        assertEquals(1.0, ExtractorRules.share(1.0, 1.0, 1.0, 0), "none working counts as one");
        assertEquals(0.0, ExtractorRules.share(Double.NaN, 1.0, 1.0, 1));
    }

    @Test
    void aFractionOfARollIsCarriedSoAMinuteRollsItsYieldExactly() {
        double carried = 0.0;
        int rolls = 0;
        for (int second = 0; second < 60; second++) {
            ExtractorRules.Pass pass = ExtractorRules.pass(4.0, Map.of(), 1.0, 1.0, carried);
            rolls += pass.rolls();
            carried = pass.carriedRolls();
            assertTrue(carried >= 0.0 && carried < 1.0, "carried " + carried);
        }
        assertEquals(4, rolls, "four rolls a minute, one second at a time");
        ExtractorRules.Pass orbit = ExtractorRules.pass(16.0, Map.of(), 2.0, 60.0, 0.0);
        assertEquals(32, orbit.rolls(), "an orbit's share of two rolls twice the yield");
    }

    @Test
    void dustComesEachPassByItsShareAndAKindThatEarnsNothingIsLeftOut() {
        ExtractorRules.Pass pass = ExtractorRules.pass(4.0, Map.of(METALLIC, 60f, ICE, 0f), 0.5, 1.0, 0.0);
        assertEquals(Map.of(METALLIC, 0.5f), pass.dust());
    }

    @Test
    void aPassThatEarnsNothingKeepsWhatWasCarried() {
        ExtractorRules.Pass stopped = ExtractorRules.pass(4.0, Map.of(METALLIC, 60f), 0.0, 1.0, 0.75);
        assertEquals(0, stopped.rolls());
        assertEquals(0.75, stopped.carriedRolls());
        assertEquals(Map.of(), stopped.dust());
        assertEquals(0.0, ExtractorRules.pass(4.0, Map.of(), 1.0, 1.0, Double.NaN).carriedRolls(), 0.07, "a carried NaN is dropped");
    }
}
