package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AlarmTimesTest {
    @Test
    void aNewOneIsQuietAndADamagedOneSoundsForItsWhile() {
        AlarmTimes alarm = new AlarmTimes();
        assertNull(alarm.reason(0));
        alarm.hit(100, 200);
        assertEquals("damage", alarm.reason(299));
        assertFalse(alarm.sounds(300));
    }

    @Test
    void aSecondHitCountsFromItselfAndNeverShortensTheFirst() {
        AlarmTimes alarm = new AlarmTimes();
        alarm.hit(100, 200);
        alarm.hit(150, 200);
        assertTrue(alarm.sounds(349));
        alarm.hit(160, 10);
        assertTrue(alarm.sounds(349), "a shorter one cut it off");
    }

    @Test
    void aCalledOneSoundsWhileAPanelCallsItAndComesBeforeDamage() {
        AlarmTimes alarm = new AlarmTimes();
        alarm.hit(0, 1000);
        alarm.start(10);
        assertEquals("called", alarm.reason(10 + AlarmTimes.CALL - 1));
        assertEquals("damage", alarm.reason(10 + AlarmTimes.CALL));
        alarm.call(60);
        assertEquals("called", alarm.reason(60));
    }

    @Test
    void silencedItIsQuietAndThePanelsSetOffBeforeCallNoMore() {
        AlarmTimes alarm = new AlarmTimes();
        alarm.hit(0, 1000);
        alarm.start(10);
        alarm.silence(20);
        assertFalse(alarm.sounds(20));
        assertTrue(alarm.silencedSince(10) && alarm.silencedSince(20), "a panel set off before or as it was silenced");
        assertFalse(alarm.silencedSince(21));
        alarm.hit(30, 100);
        assertTrue(alarm.sounds(30), "the next hit sounds it again");
    }

    @Test
    void setOffAgainInTheTickItWasSilencedItSounds() {
        AlarmTimes alarm = new AlarmTimes();
        alarm.silence(20);
        alarm.start(20);
        assertFalse(alarm.silencedSince(20));
        assertTrue(alarm.sounds(20));
    }

    @Test
    void aPanelCallsWellWithinOneCall() {
        assertTrue(AlarmPanelBlockEntity.EVERY * 2 < AlarmTimes.CALL);
    }
}
