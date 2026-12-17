package com.voidreclaimer.shipcam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CameraRulesTest {
    @Test
    void idsStartAtOneAndAreNeverGivenTwice() {
        assertEquals(1, CameraRules.nextId(CameraRules.NO_ID), "a new world's first camera is 1");
        assertEquals(1, CameraRules.nextId(-5), "a counter saved below zero (a hand edit) starts again at 1, never at 0 or less");
        Set<Integer> given = new HashSet<>();
        int last = CameraRules.NO_ID;
        for (int i = 0; i < 1000; i++) {
            last = CameraRules.nextId(last);
            assertTrue(last > CameraRules.NO_ID && given.add(last), "id " + last + " was given twice, or is no id");
        }
    }

    @Test
    void aCounterIsRaisedPastAnIdAlreadyInTheWorld() {
        assertEquals(12, CameraRules.raised(11, 12), "a camera written before a crash lost the counter's step: raised to it");
        assertEquals(500, CameraRules.raised(3, 500), "a structure's camera far ahead: raised to it");
        assertEquals(20, CameraRules.raised(20, 7), "an id behind the counter leaves it");
        assertEquals(13, CameraRules.nextId(CameraRules.raised(11, 12)), "the next camera after it is past it");
        assertEquals(CameraRules.MOST_RAISED, CameraRules.raised(3, Integer.MAX_VALUE), "an edited save's huge id: raised only to the cap");
        assertTrue(CameraRules.nextId(CameraRules.raised(3, Integer.MAX_VALUE)) > 0, "so the next id never wraps round below 1");
    }

    @Test
    void aRangeIsClampedToTheLimitAndToOneBlock() {
        assertEquals(96, CameraRules.clampRange(200, 96), "over the limit: the limit");
        assertEquals(40, CameraRules.clampRange(40, 96), "within it: as asked");
        assertEquals(96, CameraRules.clampRange(96, 96), "the limit itself");
        assertEquals(CameraRules.MIN_RANGE, CameraRules.clampRange(0, 96), "none: the least");
        assertEquals(CameraRules.MIN_RANGE, CameraRules.clampRange(-10, 96), "below none: the least");
        assertEquals(CameraRules.MIN_RANGE, CameraRules.clampRange(50, 0), "a limit under the least is the least");
    }

    @Test
    void aCameraWithNoRangeSetSeesToTheDefaultAndALowerLimitShortensEveryCamera() {
        assertEquals(64, CameraRules.range(0, 64, 96), "none set: the default");
        assertEquals(80, CameraRules.range(80, 64, 96), "one set: that one");
        assertEquals(50, CameraRules.range(80, 64, 50), "a limit lowered since it was set shortens it");
        assertEquals(50, CameraRules.range(0, 64, 50), "a default over the limit is cut to the limit");
    }
}
