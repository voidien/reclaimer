package com.voidreclaimer.gametest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class LeftPlayersTest {
    /** No one left online: no line, so a clean run's log says nothing. */
    @Test
    void aBatchThatLeavesNoOneSaysNothing() {
        assertNull(LeftPlayers.line("held_wall_climb", List.of()));
    }

    /** The words tools grep for, each player's place, and the test that joined it (or that none of ours did). */
    @Test
    void theLineNamesEachPlayerWhereItStandsAndItsTest() {
        String line = LeftPlayers.line("archive_pack", List.of(
                new LeftPlayers.Left("vr_test_7", "void_reclaimer:deep_space", 492000.4, 230.0, -9000.6, "aplayerjoinsandstays"),
                new LeftPlayers.Left("Steve", "minecraft:overworld", 0.0, 64.0, 0.0, null)));
        assertEquals("VR_LEFT_PLAYERS after batch archive_pack: 2 still online: vr_test_7 in void_reclaimer:deep_space at 492000 230 -9001"
                + " (joined by aplayerjoinsandstays); Steve in minecraft:overworld at 0 64 0 (joined by no test of ours)", line);
    }

    /** A test player is taken off after its batch; a player no test of ours joined, and a restart test's first half's, are not. */
    @Test
    void onlyOurTestPlayersAreTakenOffAndNotARestartTestsFirstHalfs() {
        assertTrue(LeftPlayers.removes("afullcollectorwithitsownerfarawaywaits"));
        assertFalse(LeftPlayers.removes(null));
        assertFalse(LeftPlayers.removes("aheldshiploadsitselfbeforerestart"));
        assertFalse(LeftPlayers.removes("aHeldShipLoadsItselfBeforeRestart"));
    }
}
