package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.ClientConfig;
import org.junit.jupiter.api.Test;

/** The black hole look's client options (the owner's answer of 2026-11-28, n1128q-bh4-config): an on/off for the full look and its quality. */
class BlackHoleQualityTest {
    /** Out of the box nothing changes: the full look on, at HIGH, as designed. */
    @Test
    void theDefaultsKeepTheLookAsDesigned() {
        assertTrue(ClientConfig.BLACK_HOLE_FULL_LOOK.getDefault());
        assertEquals(BlackHoleQuality.HIGH, ClientConfig.BLACK_HOLE_QUALITY.getDefault());
        assertEquals(BlackHoleShape.FULL_LOOKS, BlackHoleQuality.HIGH.fullLooks(true));
        assertEquals(192, BlackHoleQuality.HIGH.motes(192));
        assertEquals(BlackHoleShape.fullSegments(1000), BlackHoleShape.fullSegments(1000, BlackHoleQuality.HIGH.detail()));
        assertEquals(BlackHoleShape.rings(1000), BlackHoleShape.rings(1000, BlackHoleQuality.HIGH.detail()));
    }

    /** Off, no black hole shows the full look, at any quality. */
    @Test
    void withTheFullLookOffNoneShowsIt() {
        for (BlackHoleQuality quality : BlackHoleQuality.values()) {
            assertEquals(0, quality.fullLooks(false), quality.name());
        }
    }

    /** Each level draws fewer full looks, less detail and fewer motes than the one over it, never more. */
    @Test
    void eachLevelDrawsLessThanTheOneOverIt() {
        assertEquals(1, BlackHoleQuality.LOW.fullLooks(true));
        assertEquals(2, BlackHoleQuality.MEDIUM.fullLooks(true));
        assertEquals(0, BlackHoleQuality.LOW.motes(192));
        assertEquals(96, BlackHoleQuality.MEDIUM.motes(192));
        // A disk 1,000 pixels round, which at HIGH takes the most: 128 segments and 10 bands.
        assertEquals(64, BlackHoleShape.fullSegments(1000, BlackHoleQuality.LOW.detail()));
        assertEquals(6, BlackHoleShape.rings(1000, BlackHoleQuality.LOW.detail()));
        assertEquals(96, BlackHoleShape.fullSegments(1000, BlackHoleQuality.MEDIUM.detail()));
        assertEquals(8, BlackHoleShape.rings(1000, BlackHoleQuality.MEDIUM.detail()));
        assertEquals(128, BlackHoleShape.fullSegments(1000, BlackHoleQuality.HIGH.detail()));
        BlackHoleQuality[] levels = BlackHoleQuality.values();
        for (int i = 1; i < levels.length; i++) {
            for (double pixels : new double[] {0, 50, 150, 300, 600}) {
                assertTrue(BlackHoleShape.fullSegments(pixels, levels[i].detail()) >= BlackHoleShape.fullSegments(pixels, levels[i - 1].detail()));
                assertTrue(BlackHoleShape.rings(pixels, levels[i].detail()) >= BlackHoleShape.rings(pixels, levels[i - 1].detail()));
            }
            assertTrue(levels[i].fullLooks(true) > levels[i - 1].fullLooks(true));
            assertTrue(levels[i].motes(64) >= levels[i - 1].motes(64));
        }
    }
}
