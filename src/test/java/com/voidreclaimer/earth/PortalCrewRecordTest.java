package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** {@code debug portal crew}'s record and lines ({@link PortalCrewRecord}, idea n1201d-portal-crew-readout). */
class PortalCrewRecordTest {
    private static PortalCrewRecord.Vec v(double x, double y, double z) {
        return new PortalCrewRecord.Vec(x, y, z);
    }

    /** Turning back undoes the far side's quarter turns of the blocks ({@code StationMath.rotatePoint}), each of the four. */
    @Test
    void turningBackUndoesTheBlocksQuarterTurns() {
        net.minecraft.world.phys.Vec3 offset = new net.minecraft.world.phys.Vec3(1.5, -2.0, 3.25);
        for (int turns = -1; turns <= 4; turns++) {
            // The way from one point to another: both turn about the same middle.
            net.minecraft.world.phys.Vec3 laid = com.voidreclaimer.station.StationMath.rotatePoint(offset, turns)
                    .subtract(com.voidreclaimer.station.StationMath.rotatePoint(net.minecraft.world.phys.Vec3.ZERO, turns));
            PortalCrewRecord.Vec back = v(laid.x, laid.y, laid.z).turnedBack(turns);
            assertEquals(0.0, back.distanceTo(v(offset.x, offset.y, offset.z)), 1e-9, "turns " + turns + ": " + back);
        }
    }

    /** A crew member that kept its place reads no move and no turn; one turned twice reads the lever times the tilt, and its look the tilt. */
    @Test
    void aMemberReadsHowFarItMovedAndTurnedInTheShipsFrame() {
        PortalCrewRecord.Member kept = new PortalCrewRecord.Member("Kept", v(0, 1, -6), v(0, 0, 1), new PortalCrewRecord.Ways(true, false, false));
        kept.after(v(0, 1, -6), v(0, 0, 1), new PortalCrewRecord.Ways(false, true, false));
        assertEquals(0.0, kept.moved(), 1e-9);
        assertEquals(0.0, kept.turned(), 1e-6);
        // Turned 20° once more about the middle: six blocks out, it moves 2 sin(10°) x 6 and its look turns 20°.
        double tilt = Math.toRadians(20);
        PortalCrewRecord.Member twice = new PortalCrewRecord.Member("Twice", v(0, 0, -6), v(0, 0, 1), new PortalCrewRecord.Ways(true, false, false));
        twice.after(v(0, -6 * Math.sin(tilt), -6 * Math.cos(tilt)), v(0, -Math.sin(tilt), Math.cos(tilt)), new PortalCrewRecord.Ways(true, false, false));
        assertEquals(2 * Math.sin(tilt / 2) * 6, twice.moved(), 1e-9);
        assertEquals(20.0, twice.turned(), 1e-6);
        String line = PortalCrewRecord.line(twice);
        assertEquals("  Twice: (0.00, 0.00, -6.00) held -> (0.00, -2.05, -5.64) held: moved 2.08 blocks, look turned 20.0°", line);
        assertEquals("  Kept: (0.00, 1.00, -6.00) held -> (0.00, 1.00, -6.00) tracked by Sable: moved 0.00 blocks, look turned 0.0°", PortalCrewRecord.line(kept));
    }

    /** A crossing that never settled gives each member with no after the reason; one still waiting says so. */
    @Test
    void aCrossingThatNeverSettledSaysWhy() {
        PortalCrewRecord.Member member = new PortalCrewRecord.Member("Pilot", v(1, 0, 0), v(1, 0, 0), new PortalCrewRecord.Ways(false, false, true));
        PortalCrewRecord.Crossing crossing = new PortalCrewRecord.Crossing("Skiff", "void_reclaimer:deep_space", "void_reclaimer:ruined_earth", 40, 1, List.of(member));
        assertTrue(PortalCrewRecord.line(member).endsWith("seated -> no after: waiting for the settle"), PortalCrewRecord.line(member));
        crossing.settled("never settled: the far side could not assemble the ship");
        List<String> lines = PortalCrewRecord.lines(List.of(crossing), 1);
        assertEquals(3, lines.size(), String.valueOf(lines));
        assertEquals("Skiff, void_reclaimer:deep_space -> void_reclaimer:ruined_earth at game tick 40, blocks laid 1 quarter turn(s) round;"
                + " never settled: the far side could not assemble the ship; 1 crew", lines.get(1));
        assertEquals("  Pilot: (1.00, 0.00, 0.00) seated -> no after: never settled: the far side could not assemble the ship", lines.get(2));
    }

    /** Only the last {@link PortalCrewRecord#KEPT} crossings are kept, newest first, and the readout shows as many as asked. */
    @Test
    void theRecordKeepsTheNewestCrossings() {
        PortalCrewRecord record = new PortalCrewRecord();
        assertEquals(List.of("No ship has crossed an Atmospheric Portal this session (the last 8 are kept, in memory only)."),
                PortalCrewRecord.lines(record.newestFirst(), 1));
        for (int i = 0; i < PortalCrewRecord.KEPT + 3; i++) {
            record.add(new PortalCrewRecord.Crossing("Ship " + i, "a", "b", i, 0, new ArrayList<>()));
        }
        List<PortalCrewRecord.Crossing> kept = record.newestFirst();
        assertEquals(PortalCrewRecord.KEPT, kept.size());
        assertEquals("Ship " + (PortalCrewRecord.KEPT + 2), kept.get(0).ship());
        assertEquals("Ship 3", kept.get(kept.size() - 1).ship());
        assertEquals(1 + 2, PortalCrewRecord.lines(kept, 2).size());
        record.clear();
        assertTrue(record.newestFirst().isEmpty());
    }
}
