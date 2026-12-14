package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** The flight readout names the dampener's frame: "DAMPENER: LAUNCH TEST 64", "DAMPENER: NO VESSEL" (docs/design/ui.md, "Dampener frame key"). */
class FlightHudFrameWordTest {
    @Test
    void theReadoutNamesTheVesselOrDeepSpace() {
        assertEquals("hud.void_reclaimer.dampener_frame.space", key(FlightHudLayer.frameWord(false, "Launch Test 64")), "no vessel's frame: deep space");
        assertEquals("LAUNCH TEST 64", FlightHudLayer.frameWord(true, "Launch Test 64").getString(), "the vessel's name, in capitals");
        assertEquals("hud.void_reclaimer.dampener_frame.vessel", key(FlightHudLayer.frameWord(true, null)), "a vessel with no name");
        assertEquals("hud.void_reclaimer.dampener_frame.vessel", key(FlightHudLayer.frameWord(true, " ")), "a vessel with a blank name");
        assertEquals("hud.void_reclaimer.dampener_frame.rock", key(FlightHudLayer.frameWord(true, "void_reclaimer:towed_rock")), "a towed rock, by a plain word");
        assertEquals("hud.void_reclaimer.dampener_frame.rock", key(FlightHudLayer.frameWord(true, "void_reclaimer:rock_fragment")), "a rock's piece, by a plain word");
    }

    private static String key(Component word) {
        return word.getContents() instanceof TranslatableContents contents ? contents.getKey() : "literal " + word.getString();
    }
}
