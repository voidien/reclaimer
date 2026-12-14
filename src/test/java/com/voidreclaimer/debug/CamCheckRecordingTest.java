package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** {@code /vrclient camcheck record} and {@code replay}'s file ({@link CamCheckRecording}). */
class CamCheckRecordingTest {
    private static CamCheckRecording sample() {
        CamCheckRecording r = new CamCheckRecording(true, false, 0.5);
        r.move(10.0, 4.0, -1.0);
        r.move(20.0, 0.0, 0.0);
        r.move(31.5, 2.5, 3.0);
        r.keys(0, CamCheckRecording.THRUSTERS);
        r.keys(1, CamCheckRecording.THRUSTERS);
        r.keys(2, CamCheckRecording.THRUSTERS | CamCheckRecording.ROLL_RIGHT);
        r.keys(5, 0);
        return r;
    }

    @Test
    void aFileReadsBackAsItWasWritten() {
        CamCheckRecording r = CamCheckRecording.read(sample().write());
        assertTrue(r.helm);
        assertEquals(0.5, r.sensitivity, 1e-9);
        assertEquals(6, r.ticks(), "the last tick recorded, plus one");
        assertEquals(2, r.moves().size(), "a frame with no move is left out");
        assertArrayEquals(new double[] {6.5, 2.0}, r.cursorTotal(), 1e-9);
        assertEquals(CamCheckRecording.THRUSTERS | CamCheckRecording.ROLL_RIGHT, r.keysAt(4), "keys hold until they change");
        assertEquals(0, r.keysAt(5));
    }

    @Test
    void theCursorIsPlayedByTimeEachMoveOnce() {
        CamCheckRecording r = sample();
        assertArrayEquals(new double[] {4.0, -1.0}, r.cursorBetween(0.0, 10.0), 1e-9, "a move at the frame's own time is played then");
        assertArrayEquals(new double[] {0.0, 0.0}, r.cursorBetween(10.0, 31.0), 1e-9, "and not again");
        assertArrayEquals(new double[] {2.5, 3.0}, r.cursorBetween(31.0, 100.0), 1e-9);
    }

    @Test
    void aFileThatIsNotARecordingIsRefusedByLine() {
        assertThrows(IllegalArgumentException.class, () -> CamCheckRecording.read("hello"));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> CamCheckRecording.read(CamCheckRecording.HEADER + "\nseat helm\nsensitivity 0.5\nf x 1 2\n"));
        assertTrue(e.getMessage().contains("f x 1 2"), e.getMessage());
        assertThrows(IllegalArgumentException.class, () -> CamCheckRecording.read(CamCheckRecording.HEADER + "\nsensitivity 0.5\n"),
                "no seat");
    }
}
