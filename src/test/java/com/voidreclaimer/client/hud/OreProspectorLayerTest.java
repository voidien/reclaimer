package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

class OreProspectorLayerTest {
    private static final List<String> KINDS = List.of("iron", "copper", "alloy");

    @Test
    void theKeyWalksThroughTheOresAndBackToAny() {
        assertEquals("iron", OreProspectorLayer.next(KINDS, null));
        assertEquals("copper", OreProspectorLayer.next(KINDS, "iron"));
        assertEquals("alloy", OreProspectorLayer.next(KINDS, "copper"));
        assertNull(OreProspectorLayer.next(KINDS, "alloy"), "after the last comes any");
    }

    @Test
    void anOreThatHasGoneGoesBackToAny() {
        assertNull(OreProspectorLayer.next(KINDS, "gold"));
    }

    @Test
    void withNoOresInReachThereIsNothingToPick() {
        assertNull(OreProspectorLayer.next(List.of(), null));
    }
}
