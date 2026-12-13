package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.debug.ClampsReadout.Row;
import com.voidreclaimer.station.DockingClampBlockEntity.Status;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** The words of {@code debug clamp} ({@link ClampsReadout}): what a clamp says empty, holding, holding blocks that left its plot, and on no ship. */
class ClampsReadoutTest {
    private static final BlockPos AT = new BlockPos(12, 64, 8);

    private static Row empty(String ship, double distance, Status status) {
        return new Row(ship, AT, "south", distance, true, true, status, null, 0, 0, false, null);
    }

    private static Row holding(String holds, int held, int inPlot, boolean byPower) {
        return new Row("Alpha", AT, "south", 5, true, true, Status.DOCKED, holds, held, inPlot, byPower, null);
    }

    @Test
    void anEmptyClampSaysWhyItIsEmpty() {
        assertEquals("Alpha: clamp at 12, 64, 8 facing south, 5 blocks away, powered, face clear: empty (no visitor in front of it)",
                ClampsReadout.line(empty("Alpha", 5, Status.NO_VISITOR)));
        assertEquals("Alpha: clamp at 12, 64, 8 facing south, 5 blocks away, powered, face clear: empty (turned a ship away: not lined up)",
                ClampsReadout.line(empty("Alpha", 5, Status.MISALIGNED)));
    }

    @Test
    void aClampHeldOffAfterAReleaseByHandSaysSo() {
        Row held = new Row("Alpha", AT, "south", 5, true, false, Status.RELEASED, null, 0, 0, false, null, true);
        String line = ClampsReadout.line(held);
        assertTrue(line.endsWith(", HELD OFF since a release by hand: its power takes no vessel until it goes off or the face is clear"), line);
        assertFalse(ClampsReadout.line(empty("Alpha", 5, Status.RELEASED)).contains("HELD OFF"));
    }

    private static Row noVisitor(String why) {
        return new Row("Alpha", AT, "south", 5, true, true, Status.NO_VISITOR, null, 0, 0, false, why);
    }

    @Test
    void aClampThatFoundNoVisitorSaysHowFarOffTheNearestVesselIs() {
        // The ring's docking took three runs to show that a vessel stood 0.7 of a block high (idea t1122b-clamp-no-visitor-why).
        assertEquals("the nearest vessel, \"Visitor\", has a block 0.7 above and 0.2 east of the cell in front of the clamp, 0.7 blocks off",
                ClampsReadout.why("Visitor", 0.2, 0.7, 0));
        assertEquals("the nearest vessel, \"Visitor\", has a block 0.7 above the cell in front of the clamp, 0.7 blocks off", ClampsReadout.why("Visitor", 0, 0.7, 0));
        assertEquals("Alpha: clamp at 12, 64, 8 facing south, 5 blocks away, powered, face clear: empty (no visitor in front of it: the nearest vessel, \"V\", "
                + "has a block 0.7 above the cell in front of the clamp, 0.7 blocks off)", ClampsReadout.line(noVisitor(ClampsReadout.why("V", 0, 0.7, 0))));
    }

    @Test
    void theOffsetIsSaidLargestFirstWithAWordForEachDirection() {
        assertEquals("the nearest vessel, \"V\", has a block 3 south, 2 below and 1 east of the cell in front of the clamp, 3.7 blocks off", ClampsReadout.why("V", 1, -2, 3));
        assertEquals("the nearest vessel, \"V\", has a block 2 north and 1.5 west of the cell in front of the clamp, 2.5 blocks off", ClampsReadout.why("V", -1.5, 0, -2));
        assertTrue(ClampsReadout.why("V", 0.04, 0, 0).contains("has a block in the cell in front of the clamp, 0.0 blocks off"), ClampsReadout.why("V", 0.04, 0, 0));
    }

    @Test
    void aVesselFarOffOnlyHasItsDistanceSaid() {
        assertEquals("the nearest vessel, \"Far\", is 50 blocks off", ClampsReadout.why("Far", 30, 0, 40));
        assertTrue(ClampsReadout.why("Near", 4, 4, 4).contains("has a block 4 "), "6.9 blocks is inside the limit of " + ClampsReadout.NEAR + ": " + ClampsReadout.why("Near", 4, 4, 4));
        assertTrue(ClampsReadout.why("Edge", 0, 0, 8.5).contains(" is 8.5 blocks off"), ClampsReadout.why("Edge", 0, 0, 8.5));
    }

    @Test
    void anUnnamedVesselAndNoVesselAreSaidToo() {
        assertTrue(ClampsReadout.why("", 0, 1, 0).startsWith("the nearest vessel, an unnamed vessel, has a block 1 above"), ClampsReadout.why("", 0, 1, 0));
        assertTrue(ClampsReadout.why(null, 0, 1, 0).startsWith("the nearest vessel, an unnamed vessel,"), ClampsReadout.why(null, 0, 1, 0));
        assertTrue(ClampsReadout.line(noVisitor(ClampsReadout.NO_OTHER_VESSEL)).endsWith("empty (no visitor in front of it: no other vessel is loaded)"));
    }

    @Test
    void aReasonIsOnlyAddedWhereOneIsGiven() {
        assertTrue(ClampsReadout.line(noVisitor(null)).endsWith("empty (no visitor in front of it)"), ClampsReadout.line(noVisitor(null)));
        assertTrue(ClampsReadout.line(empty("Alpha", 5, Status.MISALIGNED)).endsWith("empty (turned a ship away: not lined up)"));
    }

    @Test
    void aClampHoldingAVesselSaysSoAndHowItLetsGo() {
        assertEquals("Alpha: clamp at 12, 64, 8 facing south, 5 blocks away, powered, face clear: holds \"Visitor\", 3 blocks, all in its ship's plot, lets go on use",
                ClampsReadout.line(holding("Visitor", 3, 3, false)));
        assertTrue(ClampsReadout.line(holding("Visitor", 3, 3, true)).endsWith(", lets go when its power goes"));
        assertTrue(ClampsReadout.line(holding("Visitor", 1, 1, false)).contains(", 1 block, all"));
        assertTrue(ClampsReadout.line(holding("", 2, 2, false)).contains("holds an unnamed vessel, 2 blocks"));
    }

    @Test
    void aHeldBlockOutsideItsPlotIsCalledOut() {
        String line = ClampsReadout.line(holding("Visitor", 3, 1, false));
        assertTrue(line.contains("3 blocks, 2 OUTSIDE its ship's plot"), line);
        assertFalse(line.contains("all in its ship's plot"), line);
        assertTrue(ClampsReadout.line(holding("Visitor", 3, 0, false)).contains("3 OUTSIDE"));
    }

    @Test
    void aClampOnNoShipOrAnUnnamedOneSaysSo() {
        assertTrue(ClampsReadout.line(empty(null, 40, Status.NOT_ON_SHIP)).startsWith("on no ship: clamp at "));
        assertTrue(ClampsReadout.line(empty(null, 40, Status.NOT_ON_SHIP)).endsWith("empty (on no ship, so it cannot dock)"));
        assertTrue(ClampsReadout.line(empty("", 40, Status.IDLE)).startsWith("an unnamed ship: clamp at "));
    }

    @Test
    void powerAndFaceAreShown() {
        Row cold = new Row("Alpha", AT, "up", 2.5, false, false, Status.BLOCKED, null, 0, 0, false, null);
        String line = ClampsReadout.line(cold);
        assertTrue(line.contains("facing up, 2.5 blocks away, unpowered, face taken"), line);
        assertTrue(line.endsWith("empty (turned a ship away: its face or a landing cell is taken)"), line);
    }

    @Test
    void everyStatusHasItsOwnWords() {
        Set<String> seen = new HashSet<>();
        for (Status status : Status.values()) {
            String words = ClampsReadout.words(status);
            assertFalse(words.isBlank(), status.name());
            assertTrue(seen.add(words), status + " shares its words with another status");
        }
    }

    @Test
    void theListIsNearestFirstWithItsCount() {
        List<String> lines = ClampsReadout.format(List.of(empty("Far", 90, Status.IDLE), empty("Near", 3, Status.IDLE), empty("Mid", 20, Status.IDLE)));
        assertEquals("3 Docking Clamps loaded in this level, nearest first", lines.get(0));
        assertTrue(lines.get(1).contains("Near:") && lines.get(2).contains("Mid:") && lines.get(3).contains("Far:"), lines.toString());
        assertEquals("1 Docking Clamp loaded in this level, nearest first", ClampsReadout.format(List.of(empty("Near", 3, Status.IDLE))).get(0));
        assertEquals(List.of("No Docking Clamp is loaded in this level"), ClampsReadout.format(List.of()));
    }
}
