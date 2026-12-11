package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.client.screen.Kit;
import org.junit.jupiter.api.Test;

class SignalBarsLayerTest {
    @Test
    void litBarsAreBrightAndUnlitOnesDullAsAToggleThatIsOff() {
        assertEquals(Kit.CYAN, SignalBarsLayer.colour(0, 3));
        assertEquals(Kit.CYAN, SignalBarsLayer.colour(2, 3));
        assertEquals(ToggleIcons.DIM, SignalBarsLayer.colour(3, 3));
        assertEquals(ToggleIcons.DIM, SignalBarsLayer.colour(0, 0));
    }

    @Test
    void theLastBarLitIsRed() {
        assertEquals(Kit.CRITICAL, SignalBarsLayer.colour(0, 1));
        assertEquals(ToggleIcons.DIM, SignalBarsLayer.colour(1, 1));
    }
}
