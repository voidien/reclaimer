package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The action bar's line drawn over the Control tab: where and how faded, as vanilla's own (known issue control-tab-rename-refusal-hidden). */
class ActionBarEchoTest {
    /** Full while more than a second is left, then fading to nothing at its end, never back up. */
    @Test
    void itFadesAsVanillasLineDoes() {
        assertEquals(255, ActionBarEcho.alpha(60));
        assertEquals(255, ActionBarEcho.alpha(20));
        assertEquals(127, ActionBarEcho.alpha(10));
        assertEquals(0, ActionBarEcho.alpha(0));
        assertEquals(0, ActionBarEcho.alpha(-1));
        int last = 256;
        for (float t = 60; t >= 0; t -= 0.25F) {
            int alpha = ActionBarEcho.alpha(t);
            assertTrue(alpha <= last, "fading at " + t);
            last = alpha;
        }
    }

    /** At vanilla's place, 68 px over the foot less the text's 4: over the Control panel at GUI scale 2 (640 x 360), where it hid. */
    @Test
    void itStandsWhereVanillasLineStands() {
        assertEquals(360 - 72, ActionBarEcho.textTop(360));
        int panelTop = (360 - 236) / 2;
        int panelBottom = panelTop + 236;
        assertTrue(ActionBarEcho.textTop(360) > panelTop && ActionBarEcho.textTop(360) + 9 < panelBottom, "inside the panel at 640 x 360");
    }
}
