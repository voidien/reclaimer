package com.voidreclaimer.api.body;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class LightPatternTest {
    private static final LightPattern BLINK = new LightPattern("test", List.of(1f, 0.5f, 0f), 2f);

    @Test
    void eachStepLastsItsTimeAndTheLoopComesRound() {
        assertEquals(1f, BLINK.brightness(0.0));
        assertEquals(1f, BLINK.brightness(1.99));
        assertEquals(0.5f, BLINK.brightness(2.0));
        assertEquals(0f, BLINK.brightness(5.0));
        assertEquals(1f, BLINK.brightness(6.0));
        assertEquals(0.5f, BLINK.brightness(6002.0));
    }

    @Test
    void aTimeBeforeZeroStillFallsOnAStep() {
        assertEquals(0f, BLINK.brightness(-0.1));
    }

    @Test
    void steadyNeverChanges() {
        for (double seconds = 0.0; seconds < 10.0; seconds += 0.37) {
            assertEquals(1f, LightPattern.STEADY.brightness(seconds));
        }
    }

    @Test
    void theRoundComesBackAndAStrangerJoinsItAtTheStart() {
        LightPattern pattern = LightPattern.PULSE;
        for (int i = 0; i < LightPattern.ROUND.size(); i++) {
            pattern = pattern.next();
        }
        assertEquals(LightPattern.PULSE, pattern);
        assertEquals(LightPattern.ROUND.get(0), BLINK.next());
    }

    @Test
    void dimScalesEachChannelAndLeavesNoAlpha() {
        assertEquals(0x402010, LightPattern.dim(0x804020, 0.5f));
        assertEquals(0x7FD4FF, LightPattern.dim(0x7FD4FF, 1f));
        assertEquals(0, LightPattern.dim(0x7FD4FF, 0f));
    }
}
