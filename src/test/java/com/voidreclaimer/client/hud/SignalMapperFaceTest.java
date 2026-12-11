package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SignalMapperFaceTest {
    @Test
    void aStormShowsItsFaceWhereTheMapWasRatherThanNothing() {
        assertEquals(SignalMapperLayer.Face.STORM, SignalMapperLayer.face(true, 0.3f), "a map heard, in a storm: the storm's face");
        assertEquals(SignalMapperLayer.Face.MAP, SignalMapperLayer.face(true, 0f), "no storm: the map");
        assertEquals(SignalMapperLayer.Face.NONE, SignalMapperLayer.face(false, 0.3f), "no map heard: nothing, storm or not");
        assertEquals(SignalMapperLayer.Face.NONE, SignalMapperLayer.face(false, 0f));
    }

    @Test
    void aStrongerStormDrawsMoreStatic() {
        assertTrue(SignalMapperLayer.stormDashes(0.01f) > 0, "even a faint storm shows some static");
        assertTrue(SignalMapperLayer.stormDashes(1f) > SignalMapperLayer.stormDashes(0.3f), "more at full strength");
        assertEquals(SignalMapperLayer.stormDashes(1f), SignalMapperLayer.stormDashes(5f), "capped at full strength");
    }
}
