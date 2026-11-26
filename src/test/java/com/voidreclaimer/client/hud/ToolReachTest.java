package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ToolReachTest {
    @Test
    void aWholeReachHasNoDecimalAndAHalfHasOne() {
        assertEquals("16", ToolReach.blocks(16.0));
        assertEquals("5.5", ToolReach.blocks(5.5));
        assertEquals("4.5", ToolReach.blocks(4.5));
        assertEquals("5.3", ToolReach.blocks(5.25));
        assertEquals("23", ToolReach.blocks(22.96));
    }

    @Test
    void theCueShowsOnlyForAHeldTriggerAFreeHandAndABlockPastTheReach() {
        assertTrue(ToolReach.outOfReach(true, true, false, 23.0, 16.0), "a laser held on rock 23 blocks off");
        assertFalse(ToolReach.outOfReach(false, true, false, 23.0, 16.0), "no trigger held");
        assertFalse(ToolReach.outOfReach(true, false, false, 23.0, 16.0), "the hand holds something: the tool is not working at all");
        assertFalse(ToolReach.outOfReach(true, true, true, 23.0, 16.0), "something is under the crosshair in reach");
        assertFalse(ToolReach.outOfReach(true, true, false, -1.0, 16.0), "nothing ahead");
        assertFalse(ToolReach.outOfReach(true, true, false, 12.0, 16.0), "a block inside the reach is not out of it");
        assertFalse(ToolReach.outOfReach(true, true, false, ToolReach.FAR + 0.1, 16.0), "a block past the far look is nothing in particular");
        assertTrue(ToolReach.outOfReach(true, true, false, ToolReach.FAR, 5.5), "the far look's last block still counts");
    }

    @Test
    void theCueNeverNamesTheReachsOwnNumber() {
        assertEquals("23", ToolReach.aheadBlocks(23.04, 16.0));
        assertEquals("16.1", ToolReach.aheadBlocks(16.02, 16.0), "just past 16 is not '16'");
        assertEquals("5.6", ToolReach.aheadBlocks(5.52, 5.5));
        assertEquals("5.6", ToolReach.aheadBlocks(5.58, 5.5));
    }

    /** A tool's trigger held with an item in the hand says why nothing happens (finding 12 of the replay of 2026-11-24). */
    @Test
    void theMiningTriggerWithAFullHandSaysSo() {
        assertTrue(ToolReach.handFull(true, false), "trigger held, hand full");
        assertFalse(ToolReach.handFull(true, true), "trigger held, hand free: the tool works");
        assertFalse(ToolReach.handFull(false, false), "no trigger: the dimmed name is enough");
    }

    /** The Tractor Beam works on its own, so with a busy hand the word stands with no key held (the owner's answer of 2026-11-25, n1125b-beam-hand-cue). */
    @Test
    void aToolThatWorksOnItsOwnSaysWhenTheHandIsFullWithNoKeyHeld() {
        assertTrue(ToolReach.handFull(false, true, false), "the beam chosen, hand full, no key");
        assertFalse(ToolReach.handFull(false, true, true), "the beam chosen, hand free: it draws items in");
        assertFalse(ToolReach.handFull(false, false, false), "a tool with a trigger and no trigger held: the dimmed name is enough");
        assertTrue(ToolReach.handFull(true, false, false), "a tool with a trigger, held, hand full");
        assertTrue(ToolReach.handFull(true, true, false), "both");
        assertFalse(ToolReach.handFull(true, true, true), "both, hand free");
    }

    @Test
    void theOreWordShowsForADiggerThatGrindsOreAimedAtOreWithAFreeHand() {
        assertTrue(ToolReach.grindsOre(true, false, true, true), "the Harvester or the Drill on ore");
        assertFalse(ToolReach.grindsOre(true, true, true, true), "the Mining Laser takes ore whole: nothing to say");
        assertFalse(ToolReach.grindsOre(false, false, true, true), "a tool that does not dig, the Tractor Beam");
        assertFalse(ToolReach.grindsOre(true, false, false, true), "the hand is busy: the tool does nothing at all");
        assertFalse(ToolReach.grindsOre(true, false, true, false), "plain rock is not ore");
    }
}
