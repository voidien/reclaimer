package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class PreviewArmingTest {
    private static final UUID PLAYER = new UUID(0, 1);
    private static final UUID HEART = new UUID(0, 2);
    private static final UUID OTHER = new UUID(0, 3);

    @Test
    void aSecondUseOnTheSameHeartInTimeGoesAhead() {
        PreviewArming arming = new PreviewArming();
        arming.arm(PLAYER, HEART, false, 100);
        assertTrue(arming.armed(PLAYER, HEART, false, 100 + PreviewArming.TICKS));
        assertTrue(arming.take(PLAYER, HEART, false, 100 + PreviewArming.TICKS), "on the last tick");
        assertFalse(arming.take(PLAYER, HEART, false, 101), "used up: a third use previews again");
    }

    @Test
    void aPreviewRunsOut() {
        PreviewArming arming = new PreviewArming();
        arming.arm(PLAYER, HEART, false, 100);
        assertFalse(arming.take(PLAYER, HEART, false, 101 + PreviewArming.TICKS));
    }

    @Test
    void anotherHeartDoesNotGoAhead() {
        PreviewArming arming = new PreviewArming();
        arming.arm(PLAYER, HEART, false, 100);
        assertFalse(arming.take(PLAYER, OTHER, false, 101));
        assertFalse(arming.take(PLAYER, HEART, false, 102), "the other heart's use spent it");
    }

    @Test
    void anotherPlayerHasTheirOwn() {
        PreviewArming arming = new PreviewArming();
        arming.arm(PLAYER, HEART, false, 100);
        assertFalse(arming.take(OTHER, HEART, false, 101));
        assertTrue(arming.take(PLAYER, HEART, false, 101));
    }

    @Test
    void forgettingDisarms() {
        PreviewArming arming = new PreviewArming();
        arming.arm(PLAYER, HEART, false, 100);
        arming.forget(PLAYER);
        assertFalse(arming.armed(PLAYER, HEART, false, 101));
        arming.arm(PLAYER, HEART, false, 100);
        arming.clear();
        assertFalse(arming.armed(PLAYER, HEART, false, 101));
    }

    @Test
    void aPreviewOfTheOtherJobDoesNotGoAhead() {
        PreviewArming arming = new PreviewArming();
        arming.arm(PLAYER, HEART, true, 100);
        assertFalse(arming.armed(PLAYER, HEART, false, 101));
        assertFalse(arming.take(PLAYER, HEART, false, 101), "the heart was set down in between: it previews again");
        assertFalse(arming.take(PLAYER, HEART, true, 102), "and the preview is spent");
        arming.arm(PLAYER, HEART, true, 100);
        assertTrue(arming.take(PLAYER, HEART, true, 101));
    }
}
