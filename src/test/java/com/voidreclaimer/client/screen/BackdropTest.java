package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.client.debug.BackdropCheck;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The backdrop behind our screens (the UI redo, row n1202k-ui-backdrop: no blur, a light tint) and its stand-in scenes. */
class BackdropTest {
    @Test
    void theTintIsALightBlackSoTheWorldShowsThrough() {
        int alpha = Kit.BACKDROP_TINT >>> 24;
        assertEquals(0, Kit.BACKDROP_TINT & 0xFFFFFF, "the tint darkens and colours nothing");
        assertTrue(alpha > 0 && alpha <= 0x40, String.format("a light tint is a quarter black at most, not %02X", alpha));
    }

    @Test
    void theStandInsRunFromTheDarkestToTheBrightest() {
        assertEquals(Set.of("space", "sky", "sun"), BackdropCheck.SCENES.keySet());
        double space = Contrast.ratio(BackdropCheck.SCENES.get("space")[0], 0xFF000000);
        double sky = Contrast.ratio(BackdropCheck.SCENES.get("sky")[0], 0xFF000000);
        double sun = Contrast.ratio(BackdropCheck.SCENES.get("sun")[0], 0xFF000000);
        assertTrue(space < 1.1 && sky > 5 && sun > sky, String.format("space %.2f, sky %.2f, sun %.2f against black", space, sky, sun));
    }
}
