package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
}
