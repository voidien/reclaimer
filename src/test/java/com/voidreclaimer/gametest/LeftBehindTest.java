package com.voidreclaimer.gametest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class LeftBehindTest {
    private static final LeftBehind.Ship OLD = new LeftBehind.Ship("vr_test_45000", "1a2b3c4d", "void_reclaimer:deep_space", 45000.2, 230, -9.6);
    private static final LeftBehind.Ship NEW = new LeftBehind.Ship(null, "5e6f7a8b", "minecraft:overworld", 0, 64, 0);

    /** Nothing new: no line, so a clean batch says nothing. */
    @Test
    void aBatchThatLeavesNothingSaysNothing() {
        assertNull(LeftBehind.chunksLine("held_wall_climb", List.of()));
        assertNull(LeftBehind.shipsLine("held_wall_climb", List.of(), 3));
        assertNull(LeftBehind.panesLine("held_wall_climb", List.of(), 144));
    }

    /** Only what was not there when the batch started counts: a ship by its id, wherever it has moved to since. */
    @Test
    void onlyWhatTheBatchAddedCounts() {
        LeftBehind.Ship moved = new LeftBehind.Ship(OLD.name(), OLD.id(), OLD.dimension(), 50000, 230, 0);
        assertEquals(List.of(NEW), LeftBehind.added(List.of(OLD), List.of(moved, NEW), LeftBehind.Ship::id));
        LeftBehind.Pane pane = new LeftBehind.Pane("minecraft:overworld", 1, 2, 3);
        LeftBehind.Pane other = new LeftBehind.Pane("void_reclaimer:deep_space", 1, 2, 3);
        assertEquals(List.of(other), LeftBehind.added(List.of(pane), List.of(pane, other), Function.identity()));
        assertEquals(List.of(), LeftBehind.added(List.of(pane, other), List.of(pane), Function.identity()));
    }

    /** A forced chunk is freed between batches, a player's has its own line and a ticket with a timeout ends: none of them counts. */
    @Test
    void onlyATicketThatNeverRunsOutAndIsNotFreedCounts() {
        assertTrue(LeftBehind.outlastsTheBatch("neoforge:forced_block", 0));
        assertTrue(LeftBehind.outlastsTheBatch("start", 0));
        assertFalse(LeftBehind.outlastsTheBatch("forced", 0));
        assertFalse(LeftBehind.outlastsTheBatch("player", 0));
        assertFalse(LeftBehind.outlastsTheBatch("void_reclaimer_catch_up", 100));
    }

    /** The words tools grep for, a ship's name or "unnamed", its id, level and place, and the count of all ships. */
    @Test
    void theShipsLineNamesEachNewShipWhereItIs() {
        assertEquals("VR_LEFT_SHIPS after batch scene_portal: 2 new still loaded (5 in all): vr_test_45000 (1a2b3c4d) in"
                + " void_reclaimer:deep_space at 45000 230 -10; unnamed (5e6f7a8b) in minecraft:overworld at 0 64 0",
                LeftBehind.shipsLine("scene_portal", List.of(OLD, NEW), 5));
    }

    /** The chunks line gives each chunk's level, north-west block and ticket type. */
    @Test
    void theChunksLineNamesEachChunkAndItsTicket() {
        assertEquals("VR_LEFT_CHUNKS after batch defaultbatch: 1 newly held by a ticket that never runs out (not forced, not a player's):"
                + " void_reclaimer:deep_space chunk at 480 -192 (neoforge:forced_block)",
                LeftBehind.chunksLine("defaultbatch", List.of(new LeftBehind.Chunk("void_reclaimer:deep_space", 480, -192, "neoforge:forced_block"))));
    }

    /** A long list names the first five and counts the rest. */
    @Test
    void thePanesLineNamesTheFirstFiveAndCountsTheRest() {
        List<LeftBehind.Pane> panes = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            panes.add(new LeftBehind.Pane("minecraft:overworld", i, 64, 0));
        }
        assertEquals("VR_LEFT_PORTAL_PANES after batch scene_portal: 7 new on the lit portal list (9 in all): minecraft:overworld at 0 64 0;"
                + " minecraft:overworld at 1 64 0; minecraft:overworld at 2 64 0; minecraft:overworld at 3 64 0; minecraft:overworld at 4 64 0;"
                + " and 2 more", LeftBehind.panesLine("scene_portal", panes, 9));
    }

    /** The words tools grep for, each marked ship once, by name or "unnamed", id, level and the game tick it was first seen. */
    @Test
    void theMarkedShipsLineNamesEachShipOnceAtTheTickItWasFirstSeen() {
        assertNull(LeftBehind.markedLine("ship_save_docked", List.of()));
        List<LeftBehind.Marked> seen = new ArrayList<>();
        LeftBehind.Marked docked = new LeftBehind.Marked("vr_test_354000", "1a2b3c4d", "void_reclaimer:deep_space", 5937);
        LeftBehind.note(seen, List.of(docked));
        LeftBehind.note(seen, List.of(new LeftBehind.Marked("vr_test_354000", "1a2b3c4d", "void_reclaimer:deep_space", 5938),
                new LeftBehind.Marked(null, "5e6f7a8b", "minecraft:overworld", 6021)));
        assertEquals("VR_LEFT_MARKED_SHIPS after batch defaultBatch:1: 2 listed while marked removed at a tick's start, as an autosave then"
                + " would meet them: vr_test_354000 (1a2b3c4d) in void_reclaimer:deep_space at game tick 5937; unnamed (5e6f7a8b) in"
                + " minecraft:overworld at game tick 6021", LeftBehind.markedLine("defaultBatch:1", seen));
    }

    /** The words tools grep for, each new test vessel kept unloaded by name, id, level, place and tick, and the count of all; only vr_test_ names. */
    @Test
    void theSavedVesselsLineNamesEachTestVesselKeptUnloaded() {
        assertNull(LeftBehind.vesselsLine("relay_on_a_ship", List.of(), 2));
        assertTrue(LeftBehind.isTestVessel("vr_test_176800"));
        assertFalse(LeftBehind.isTestVessel("DockSaved"));
        assertFalse(LeftBehind.isTestVessel(null));
        assertEquals("VR_LEFT_SAVED_VESSELS after batch relay_on_a_ship: 1 new test vessels unloaded and kept, to load again with their chunk"
                + " (2 in all): vr_test_176800 (1a2b3c4d) in void_reclaimer:deep_space at 176800 229 3000, unloaded in game tick 4410",
                LeftBehind.vesselsLine("relay_on_a_ship", List.of(new LeftBehind.Vessel("vr_test_176800", "1a2b3c4d", "void_reclaimer:deep_space",
                        176800.4, 229, 3000, 4410)), 2));
    }
}
