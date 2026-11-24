package com.voidreclaimer.client.input;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** How long a pulse's echo stays and how bright (row n1123q-far-echo-stays): until the next pulse is ready, full until its last two seconds. */
class EchoTimingTest {
    @Test
    void anEchoStaysUntilTheNextPulseIsReady() {
        assertEquals(200, EchoTiming.displayTicks(10), "the default cooldown of ten seconds");
        assertEquals(400, EchoTiming.displayTicks(20));
    }

    @Test
    void aShortCooldownStillShowsTheEchoForSixSecondsAndALongOneForNoMoreThanThirty() {
        assertEquals(EchoTiming.MIN_DISPLAY_TICKS, EchoTiming.displayTicks(0));
        assertEquals(EchoTiming.MIN_DISPLAY_TICKS, EchoTiming.displayTicks(5));
        assertEquals(EchoTiming.MAX_DISPLAY_TICKS, EchoTiming.displayTicks(600));
    }

    @Test
    void anEchoIsAtFullBrightnessUntilItsLastTwoSeconds() {
        int stays = EchoTiming.displayTicks(10);
        for (int age = 0; age <= stays - EchoTiming.FADE_TICKS; age++) {
            assertEquals(1f, EchoTiming.fade(age, stays), 0f, "age " + age);
        }
    }

    @Test
    void anEchoFadesEvenlyOverItsLastTwoSecondsAndIsGoneAtTheEnd() {
        int stays = EchoTiming.displayTicks(10);
        float before = 1f;
        for (int age = stays - EchoTiming.FADE_TICKS + 1; age < stays; age++) {
            float fade = EchoTiming.fade(age, stays);
            assertTrue(fade < before && fade > 0f, "age " + age + " reads " + fade + " after " + before);
            before = fade;
        }
        assertEquals(0.5f, EchoTiming.fade(stays - EchoTiming.FADE_TICKS / 2, stays), 1e-6f);
        assertEquals(0f, EchoTiming.fade(stays, stays), 0f);
        assertEquals(0f, EchoTiming.fade(stays + 5, stays), 0f);
    }
}
