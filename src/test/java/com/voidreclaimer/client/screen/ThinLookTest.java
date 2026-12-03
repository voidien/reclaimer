package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.client.debug.BackdropCheck;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Kit 3's controls (the UI redo, step 4): every state reads, and each state looks unlike the others. */
class ThinLookTest {
    private static final Map<String, ThinLook> LOOKS = Map.of("REST", ThinLook.REST, "LIT", ThinLook.LIT, "CHOSEN", ThinLook.CHOSEN,
            "INACTIVE", ThinLook.INACTIVE, "TEXT_BOX", ThinLook.TEXT_BOX, "TYPING", ThinLook.TYPING);

    @Test
    void everyStatesLabelReadsOnItsFaceOverTheBrightestBackdrop() {
        // The face at the default opacity on a kit 3 panel at the default opacity, over a sun under the tint: the worst a label sits on.
        int sun = BackdropCheck.SCENES.get("sun")[0];
        int panel = Contrast.over(ScreenOpacity.of(Kit.HUD_GROUND, ScreenOpacity.DEFAULT_PERCENT), Contrast.over(Kit.BACKDROP_TINT, sun));
        LOOKS.forEach((name, look) -> {
            int face = Contrast.over(ScreenOpacity.of(look.fill(), ScreenOpacity.DEFAULT_PERCENT), panel);
            double ratio = Contrast.ratio(look.text(), face);
            assertTrue(ratio >= Contrast.READABLE, String.format("%s's label on %06X reads at %.2f:1", name, face & 0xFFFFFF, ratio));
        });
    }

    @Test
    void aButtonShowsWhetherItIsChosenLitOrOff() {
        assertEquals(ThinLook.INACTIVE, ThinLook.of(false, true, true), "a button that can't be pressed looks it, chosen or not");
        assertEquals(ThinLook.CHOSEN, ThinLook.of(true, true, false));
        assertEquals(ThinLook.CHOSEN, ThinLook.of(true, true, true), "the open tab stays chosen under the mouse");
        assertEquals(ThinLook.LIT, ThinLook.of(true, false, true));
        assertEquals(ThinLook.REST, ThinLook.of(true, false, false));
        assertNotEquals(ThinLook.REST.edge(), ThinLook.LIT.edge(), "the mouse lights the edge");
        assertNotEquals(ThinLook.REST.fill(), ThinLook.CHOSEN.fill(), "a chosen tab has a face of its own, not only an edge");
        assertNotEquals(ThinLook.REST.text(), ThinLook.INACTIVE.text(), "a button that can't be pressed has dim text");
        assertNotEquals(ThinLook.TEXT_BOX.edge(), ThinLook.TYPING.edge(), "a text box shows it has the focus");
    }

    @Test
    void theLooksUseOnlyTheKitsColours() {
        java.util.Set<Integer> kit = java.util.Set.of(Kit.ROW, Kit.CYAN_DIM, Kit.HUD_GROUND, Kit.ANDESITE, Kit.CYAN, Kit.OUTLINE, Kit.TEXT,
                Kit.DIM);
        LOOKS.forEach((name, look) -> {
            assertTrue(kit.contains(look.fill()) && kit.contains(look.edge()) && kit.contains(look.text()), name + " uses a colour Kit does not name");
        });
    }
}
