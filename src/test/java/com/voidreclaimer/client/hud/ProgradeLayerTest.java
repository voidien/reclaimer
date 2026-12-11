package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.ship.Attitude;
import com.voidreclaimer.ship.HelmBlockEntity;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** The prograde and retrograde marks on the marker base (docs/design/ui.md, "Marker layers"): shape, colour, way and when they show, as before the move. */
class ProgradeLayerTest {
    @Test
    void bothMarksAreSquareAndCentred() {
        for (MarkerShape shape : List.of(MarkerShape.PROGRADE, MarkerShape.RETROGRADE)) {
            List<String> rows = shape.rows();
            assertEquals(MarkerShape.FLIGHT_SIZE, shape.size(), "rows");
            for (String row : rows) {
                assertEquals(MarkerShape.FLIGHT_SIZE, row.length(), "a row: " + row);
                assertEquals(new StringBuilder(row).reverse().toString(), row, "mirrored left to right, so it centres on its point: " + row);
            }
            // The ring's middle row crosses the centre column with a gap either side: the mark's point is its centre.
            int half = MarkerShape.FLIGHT_SIZE / 2;
            assertEquals('#', rows.get(half).charAt(half), "a pixel on the point itself");
            assertTrue(shape.spans().stream().anyMatch(span -> span[1] == 0 && span[0] <= 0 && span[2] > 0), "a fill on the point itself");
        }
    }

    @Test
    void theTwoMarksDiffer() {
        assertNotEquals(MarkerShape.PROGRADE.rows(), MarkerShape.RETROGRADE.rows());
    }

    @Test
    void aheadItMarksTheWayInCyanAndBehindItTurnsToRetrogradeTheOtherWay() {
        Vec3 eyes = new Vec3(1000, 64, -2000);
        Vector3d way = new Vector3d(0, 0, 3);
        MarkSource.Mark ahead = ProgradeLayer.mark(eyes, way, true);
        assertEquals(MarkerShape.PROGRADE, ahead.shape());
        assertEquals(new Vec3(0, 0, 1), ahead.at().subtract(eyes), "the way, from the eyes");
        MarkSource.Mark behind = ProgradeLayer.mark(eyes, way, false);
        assertEquals(MarkerShape.RETROGRADE, behind.shape());
        assertEquals(new Vec3(0, 0, -1), behind.at().subtract(eyes), "where the ship comes from");
        for (MarkSource.Mark mark : List.of(ahead, behind)) {
            assertEquals(Kit.CYAN, mark.colour(true), "cyan on the screen");
            assertEquals(Kit.DIM, mark.colour(false), "dim at its edge");
            assertNull(mark.label(), "no label");
            assertFalse(mark.outlined());
        }
    }

    @Test
    void shownOnAShipAtAHelmFastEnoughWithNoDebugScreen() {
        assertTrue(ProgradeLayer.shown(false, readout(true, 0.1)));
        assertFalse(ProgradeLayer.shown(false, readout(true, 0.09)), "too slow to point anywhere");
        assertFalse(ProgradeLayer.shown(false, readout(false, 5)), "not on a ship");
        assertFalse(ProgradeLayer.shown(true, readout(true, 5)), "the debug screen over it");
        assertFalse(ProgradeLayer.shown(false, HelmBlockEntity.Readout.EMPTY));
    }

    @Test
    void itIsDrawnWhereItPointsNotMovedOffOtherMarks() {
        assertFalse(new ProgradeLayer().apart());
    }

    private static HelmBlockEntity.Readout readout(boolean onShip, double speed) {
        return new HelmBlockEntity.Readout(onShip, 1, new double[6], new double[6], 0, 0, 0, 0, new double[] {speed, 0, 0}, new double[3],
                Attitude.LEVEL, "", false, "", null, 0.0, 0.0, 0.0, 0.0);
    }
}
