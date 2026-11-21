package com.voidreclaimer.blackhole;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

class SurveyProbesTest {
    private static TranslatableContents told(int holes) {
        return (TranslatableContents) SurveyProbes.told(holes, 10_000).getContents();
    }

    @Test
    void aProbeThatFeltOneBlackHoleSaysOneAndMoreSayHowMany() {
        assertEquals("message.void_reclaimer.survey_probe.some_one", told(1).getKey());
        assertEquals("message.void_reclaimer.survey_probe.some", told(2).getKey());
        assertEquals("message.void_reclaimer.survey_probe.some", told(12).getKey());
        // Both lines are given the count and the range, in that order: the one-hole line leaves the count out and reads only the range (%2$s).
        assertArrayEquals(new Object[] {12, 10_000}, told(12).getArgs());
        assertArrayEquals(new Object[] {1, 10_000}, told(1).getArgs());
    }

    @Test
    void aProbeThatFeltNoneSaysSoWithTheRangeAlone() {
        assertEquals("message.void_reclaimer.survey_probe.none", told(0).getKey());
        assertArrayEquals(new Object[] {10_000}, told(0).getArgs());
    }
}
