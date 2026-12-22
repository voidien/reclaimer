package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EnergyBarLayerTest {
    @Test
    void theChargeMarkStandsOnTheCellThatFillsNext() {
        assertEquals(0, EnergyBarLayer.nextCell(0), "an empty bar's first cell");
        assertEquals(0, EnergyBarLayer.nextCell(1), "half a cell is still filling");
        assertEquals(1, EnergyBarLayer.nextCell(2));
        assertEquals(9, EnergyBarLayer.nextCell(19));
        assertEquals(-1, EnergyBarLayer.nextCell(20), "a full bar has no cell to fill");
    }

    @Test
    void theChargeMarkStaysInsideItsCell() {
        for (int[][] boxes : new int[][][] {EnergyBarLayer.PLUS_EDGE, EnergyBarLayer.PLUS}) {
            for (int[] box : boxes) {
                assertTrue(box[0] >= 0 && box[1] >= 0 && box[2] <= 9 && box[3] <= 9 && box[0] < box[2] && box[1] < box[3], java.util.Arrays.toString(box));
            }
        }
    }
}
