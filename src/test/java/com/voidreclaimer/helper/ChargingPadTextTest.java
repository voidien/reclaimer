package com.voidreclaimer.helper;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** A Charging Pad's right-click and goggles lines read "1 drone", not "1 drones". */
class ChargingPadTextTest {
    private static TranslatableContents state(int charging) {
        return (TranslatableContents) ChargingPadBlockEntity.stateLine(500, 4_000, charging, 16).getContents();
    }

    private static TranslatableContents drones(int charging) {
        return (TranslatableContents) ChargingPadBlockEntity.dronesLine(charging, 16).getContents();
    }

    @Test
    void theRightClickSaysOneDroneInTheSingularAndNoneAndManyInThePlural() {
        assertEquals("message.void_reclaimer.charging_pad.state_one", state(1).getKey());
        assertEquals("message.void_reclaimer.charging_pad.state", state(0).getKey());
        assertEquals("message.void_reclaimer.charging_pad.state", state(3).getKey());
        // Both lines are given the same four values, in that order: the singular reads the energy and the reach as %1$s, %2$s and %4$s.
        assertArrayEquals(new Object[] {500, 4_000, 1, 16L}, state(1).getArgs());
        assertArrayEquals(new Object[] {500, 4_000, 3, 16L}, state(3).getArgs());
    }

    @Test
    void theGogglesSayOneDroneInTheSingularAndNoneAndManyInThePlural() {
        assertEquals("goggles.void_reclaimer.charging_pad.drones_one", drones(1).getKey());
        assertEquals("goggles.void_reclaimer.charging_pad.drones", drones(0).getKey());
        assertEquals("goggles.void_reclaimer.charging_pad.drones", drones(2).getKey());
        assertArrayEquals(new Object[] {1, 16L}, drones(1).getArgs());
        assertArrayEquals(new Object[] {2, 16L}, drones(2).getArgs());
    }

    private static String body(int bodies, boolean bodyShort) {
        return ChargingPadBlockEntity.bodyLine(bodies, bodyShort).map(line -> ((TranslatableContents) line.getContents()).getKey()).orElse("");
    }

    @Test
    void aBodyOnThePadIsChargedOrShortOfPowerAndAnEmptyPadSaysNeither() {
        assertEquals("", body(0, false));
        assertEquals("goggles.void_reclaimer.charging_pad.body", body(1, false));
        assertEquals("goggles.void_reclaimer.charging_pad.body_short", body(0, true));
        assertEquals("goggles.void_reclaimer.charging_pad.body", body(1, true), "the last of the power went to the first of two bodies");
    }
}
