package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class KitTest {
    private static final int WIDTH = 320;
    private static final int HEIGHT = 236;

    @Test
    void aRoomyScreenGetsTheWholeFrame() {
        // 1920x1080 at GUI scale 3: 640x360.
        assertEquals(Kit.MARGIN, Kit.margin(WIDTH, HEIGHT, 640, 360));
    }

    @Test
    void aTightScreenGetsWhatFits() {
        // 1280x720 at GUI scale 3 is 240 tall, the reason the Replicator is 236 (docs/design/replicator-and-tools.md).
        assertEquals(2, Kit.margin(WIDTH, HEIGHT, 426, 240));
        // 1920x1080 at GUI scale 4: 480x270.
        assertEquals(17, Kit.margin(WIDTH, HEIGHT, 480, 270));
    }

    @Test
    void theNarrowerSideDecides() {
        assertEquals(5, Kit.margin(WIDTH, HEIGHT, WIDTH + 10, 600));
    }

    @Test
    void aScreenSmallerThanThePanelGetsNone() {
        assertEquals(0, Kit.margin(WIDTH, HEIGHT, 300, 200));
    }

    @Test
    void contentLaidOutSixInStartsOnThePlainMiddle() {
        assertEquals(Kit.BORDER, Kit.MARGIN + 6);
    }
}
