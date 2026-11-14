package com.voidreclaimer.blackhole;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** What a black hole's inner band spends on a vessel's blocks in one look: harder blocks hold longer and shield those behind ({@link TideMath}). */
class TideMathTest {
    /** Stone's hardness, the config's default scale. */
    private static final double STONE = 1.5;

    @Test
    void aBlockNoHarderThanTheScaleCostsOneTearAndAHarderOneItsShare() {
        assertEquals(1.0, TideMath.cost(0.8, STONE), 1e-9, "light alloy plate");
        assertEquals(1.0, TideMath.cost(1.2, STONE), 1e-9, "hull plate");
        assertEquals(1.0, TideMath.cost(1.5, STONE), 1e-9, "stone itself");
        assertEquals(8.0 / 1.5, TideMath.cost(8.0, STONE), 1e-9, "armored plate");
        assertEquals(1.0, TideMath.cost(0.0, STONE), 1e-9, "a block that breaks at once");
    }

    @Test
    void aScaleOfNoneMakesEveryBlockCostOne() {
        assertEquals(1.0, TideMath.cost(8.0, 0.0), 1e-9);
        assertEquals(1.0, TideMath.cost(50.0, 0.0), 1e-9);
    }

    @Test
    void softBlocksBreakNearestFirstAndTheOwedUnderOneIsCarried() {
        List<Integer> broken = new ArrayList<>();
        TideMath.Spent spent = spend(3.7, new double[] {1, 1, 1, 1, 1}, Set.of(), broken, 64);
        assertEquals(List.of(0, 1, 2), broken);
        assertEquals(3, spent.broken());
        assertEquals(0.7, spent.owed(), 1e-9);
    }

    @Test
    void aHardBlockHoldsAndTheBlocksBehindItWait() {
        List<Integer> broken = new ArrayList<>();
        TideMath.Spent spent = spend(3.7, new double[] {8.0 / 1.5, 1, 1, 1}, Set.of(), broken, 64);
        assertEquals(List.of(), broken, "a block behind the armored plate broke before it");
        assertEquals(3.7, spent.owed(), 1e-9, "the owed is carried whole while the hard block holds");
    }

    @Test
    void aHardBlockBreaksOnceTheOwedPaysForItAndTheRestGoesOn() {
        List<Integer> broken = new ArrayList<>();
        TideMath.Spent spent = spend(7.5, new double[] {8.0 / 1.5, 1, 1, 1}, Set.of(), broken, 64);
        assertEquals(List.of(0, 1, 2), broken);
        assertEquals(7.5 - 8.0 / 1.5 - 2, spent.owed(), 1e-9);
    }

    @Test
    void aHardBlockFurtherInLineHoldsTheOnesBehindIt() {
        List<Integer> broken = new ArrayList<>();
        TideMath.Spent spent = spend(4.0, new double[] {1, 1, 8.0 / 1.5, 1}, Set.of(), broken, 64);
        assertEquals(List.of(0, 1), broken);
        assertEquals(2.0, spent.owed(), 1e-9, "the owed left is carried for the hard block");
    }

    @Test
    void aBlockAnAddonKeepsCostsNothingAndTheNextIsTried() {
        List<Integer> broken = new ArrayList<>();
        TideMath.Spent spent = spend(2.5, new double[] {1, 1, 1, 1}, Set.of(0), broken, 64);
        assertEquals(List.of(1, 2), broken);
        assertEquals(0.5, spent.owed(), 1e-9);
    }

    @Test
    void theLookStopsAtItsMostAndKeepsOnlyTheOwedUnderOne() {
        List<Integer> broken = new ArrayList<>();
        TideMath.Spent spent = spend(10.25, new double[] {1, 1, 1, 1, 1, 1}, Set.of(), broken, 2);
        assertEquals(List.of(0, 1), broken);
        assertEquals(0.25, spent.owed(), 1e-9);
    }

    @Test
    void withNoHardnessScaleAnArmoredPlateBreaksAsAnyOther() {
        List<Integer> broken = new ArrayList<>();
        double armored = TideMath.cost(8.0, 0.0);
        spend(3.7, new double[] {armored, 1, 1, 1}, Set.of(), broken, 64);
        assertEquals(List.of(0, 1, 2), broken);
    }

    @Test
    void aGoneVesselStopsTheLook() {
        List<Integer> broken = new ArrayList<>();
        TideMath.Spent spent = TideMath.spend(5.0, 5, i -> 1.0, i -> broken.add(i), 64, () -> broken.size() >= 2);
        assertEquals(List.of(0, 1), broken);
        assertEquals(2, spent.broken());
    }

    private static TideMath.Spent spend(double owed, double[] costs, Set<Integer> kept, List<Integer> broken, int most) {
        return TideMath.spend(owed, costs.length, i -> costs[i], i -> {
            if (kept.contains(i)) {
                return false;
            }
            broken.add(i);
            return true;
        }, most, () -> false);
    }
}
