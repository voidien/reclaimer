package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Create's goggles readout is claimed for the marks' labels (known issue L187). */
class GogglesClaimTest {
    private static final int LINE = 10;
    private static final int HEIGHT = 9;

    @Test
    void theClaimIsTheBoxCreateDrawsRoundItsLines() {
        // A name and two lines, the widest 120, from the text's corner at 192, 108.
        assertArrayEquals(new int[] {188, 104, 316, 142}, GogglesClaim.box(192, 108, new int[] {80, 120, 60}, new int[] {10, 10, 10}));
        assertArrayEquals(new int[] {6, 6, 14, 14}, GogglesClaim.box(10, 10, new int[0], new int[0]), "no lines: the frame alone");
    }

    @Test
    void aMarksLabelBesideTheCrosshairKeepsOffTheReadout() {
        // GUI 320 x 240: Create hangs its box right of the crosshair, the text's corner at 192, 108 (20 right and 12 up of the middle,
        // then its 12 px); a wreck's mark just under and right of the crosshair sends its label up over it, onto the box.
        int[] readout = GogglesClaim.box(192, 108, new int[] {110, 90}, new int[] {10, 10});
        List<int[]> dots = List.of(new int[] {230, 130});
        int[] widths = {66};
        int[] free = KeepOut.labels(dots, widths, 320, 240, new ArrayList<>(), List.of(), LINE, HEIGHT)[0];
        assertTrue(touches(free, widths[0], readout), "with nothing claimed the label lies on the readout, so the case is real");
        int[] kept = KeepOut.labels(dots, widths, 320, 240, new ArrayList<>(), List.of(readout), LINE, HEIGHT)[0];
        assertFalse(touches(kept, widths[0], readout), "claimed, the label keeps off the readout: at " + kept[0] + ", " + kept[1]);
    }

    private static boolean touches(int[] label, int w, int[] rect) {
        return label[0] < rect[2] && rect[0] < label[0] + w && label[1] < rect[3] && rect[1] < label[1] + HEIGHT;
    }
}
