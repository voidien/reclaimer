package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WeakSignalToneTest {
    private static final double BELOW = 0.15;

    @Test
    void itSoundsOnceAsTheWarningComesUp() {
        WeakSignalTone tone = new WeakSignalTone();
        assertFalse(tone.note(true, false, 0.5, BELOW));
        assertTrue(tone.note(true, true, 0.1, BELOW));
        assertFalse(tone.note(true, true, 0.1, BELOW));
        assertFalse(tone.note(true, true, 0.05, BELOW));
    }

    @Test
    void driftingAlongTheLineDoesNotChimeAgain() {
        WeakSignalTone tone = new WeakSignalTone();
        assertTrue(tone.note(true, true, 0.14, BELOW));
        assertFalse(tone.note(true, false, 0.16, BELOW));
        assertFalse(tone.note(true, true, 0.14, BELOW));
    }

    @Test
    void aSignalWellClearArmsItAgain() {
        WeakSignalTone tone = new WeakSignalTone();
        assertTrue(tone.note(true, true, 0.1, BELOW));
        assertFalse(tone.note(true, false, 0.3, BELOW));
        assertTrue(tone.note(true, true, 0.1, BELOW));
    }

    @Test
    void aLostOrEndedLinkArmsItAgain() {
        WeakSignalTone tone = new WeakSignalTone();
        assertTrue(tone.note(true, true, 0.1, BELOW));
        assertFalse(tone.note(true, false, 0, BELOW));
        assertTrue(tone.note(true, true, 0.1, BELOW));
        assertFalse(tone.note(false, false, 1, BELOW));
        assertTrue(tone.note(true, true, 0.1, BELOW));
    }

    @Test
    void aResetForgetsIt() {
        WeakSignalTone tone = new WeakSignalTone();
        assertTrue(tone.note(true, true, 0.1, BELOW));
        assertTrue(tone.sounded());
        tone.reset();
        assertFalse(tone.sounded());
    }
}
