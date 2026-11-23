package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

class DustMeterAmountTest {
    @Test
    void noDustReadsZeroAndTheFirstGrainsShowAsTenths() {
        assertEquals("0", DustMeterAmount.text(0f));
        assertEquals("0.1", DustMeterAmount.text(0.04f), "the least trace is not 0.0: First Dust is already granted");
        assertEquals("0.1", DustMeterAmount.text(0.1f));
        assertEquals("0.3", DustMeterAmount.text(0.1f + 0.1f + 0.1f));
        assertEquals("0.7", DustMeterAmount.text(0.7f));
        assertEquals("0.9", DustMeterAmount.text(0.99999f));
    }

    @Test
    void fromOneOnItIsWholeDustRoundedDown() {
        assertEquals("1", DustMeterAmount.text(1f));
        assertEquals("12", DustMeterAmount.text(12.7f));
        assertEquals("200", DustMeterAmount.text(200f));
    }

    @Test
    void theStepChangesExactlyWhenTheTextDoes() {
        float[] amounts = {0f, 0.04f, 0.1f, 0.19f, 0.2f, 0.95f, 1f, 1.5f, 2f, 12.1f, 12.9f, 13f};
        for (int i = 1; i < amounts.length; i++) {
            boolean sameText = DustMeterAmount.text(amounts[i - 1]).equals(DustMeterAmount.text(amounts[i]));
            boolean sameStep = DustMeterAmount.step(amounts[i - 1]) == DustMeterAmount.step(amounts[i]);
            assertEquals(sameText, sameStep, amounts[i - 1] + " to " + amounts[i]);
        }
        assertNotEquals(DustMeterAmount.step(0.9f), DustMeterAmount.step(9f), "0.9 and 9 are different readings");
    }
}
