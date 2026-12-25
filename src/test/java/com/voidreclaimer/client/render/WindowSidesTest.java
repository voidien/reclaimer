package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.hull.PlateShape;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.Half;
import org.junit.jupiter.api.Test;

/** What a window is drawn with: a slope as one sheet of glass, a pane as a closed cross. */
class WindowSidesTest {
    /** The space the sides close in, which is only right when each faces outward and none is missing. */
    private static double volume(List<PlateShape.Side> sides) {
        double six = 0;
        for (PlateShape.Side side : sides) {
            float[] c = side.corners();
            for (int i = 3; i + 5 < c.length; i += 3) {
                six += c[0] * ((double) c[i + 1] * c[i + 5] - (double) c[i + 2] * c[i + 4]) + c[1] * ((double) c[i + 2] * c[i + 3] - (double) c[i] * c[i + 5])
                        + c[2] * ((double) c[i] * c[i + 4] - (double) c[i + 1] * c[i + 3]);
            }
        }
        return six / 6;
    }

    @Test
    void aPaneIsClosedWhateverItJoins() {
        for (int arms = 0; arms < 16; arms++) {
            List<PlateShape.Side> sides = WindowSides.pane(arms);
            assertEquals((4 + 14 * Integer.bitCount(arms)) / 256.0, volume(sides), 1e-6, "arms " + Integer.toBinaryString(arms));
            for (PlateShape.Side side : sides) {
                float[] c = side.corners();
                float x = (c[4] - c[1]) * (c[8] - c[2]) - (c[5] - c[2]) * (c[7] - c[1]);
                float y = (c[5] - c[2]) * (c[6] - c[0]) - (c[3] - c[0]) * (c[8] - c[2]);
                float z = (c[3] - c[0]) * (c[7] - c[1]) - (c[4] - c[1]) * (c[6] - c[0]);
                assertTrue(x * side.nx() + y * side.ny() + z * side.nz() > 0, "a side of arms " + Integer.toBinaryString(arms) + " is wound the other way");
            }
        }
        long north = 1 << Direction.NORTH.get2DDataValue();
        long south = 1 << Direction.SOUTH.get2DDataValue();
        assertEquals(2, WindowSides.pane((int) (north | south)).stream().filter(side -> side.on() == null).count(), "in a row it has one flat face each way");
    }

    @Test
    void aSlopeIsOneSheetSeenFromBothSides() {
        for (PlateShape shape : PlateShape.SLOPING) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                for (Half half : Half.values()) {
                    List<PlateShape.Side> sides = WindowSides.of(shape, facing, half);
                    long slants = shape.sides(facing, half).stream().filter(side -> side.on() == null).count();
                    assertEquals(2 * slants, sides.stream().filter(side -> side.on() == null).count(), shape + ": its slants, from both sides");
                    assertEquals(0, volume(sides), 1e-6, shape + ": every side has its back");
                }
            }
        }
        List<PlateShape.Side> slope = WindowSides.of(PlateShape.SLOPE, Direction.SOUTH, Half.BOTTOM);
        assertTrue(slope.stream().noneMatch(side -> side.on() == Direction.DOWN || side.on() == Direction.SOUTH), "no step under it");
        assertEquals(2, slope.stream().filter(side -> side.on() == Direction.EAST).count(), "the triangle that closes a row");
        assertEquals(2, WindowSides.of(PlateShape.HIGH_SLOPE, Direction.SOUTH, Half.BOTTOM).stream().filter(side -> side.on() == Direction.NORTH).count(),
                "the upper half of a long slope closes the half block under its foot");
    }

    @Test
    void theOtherShapesAreAsTheirPlatesAre() {
        for (PlateShape shape : List.of(PlateShape.PANEL, PlateShape.SLAB, PlateShape.POST, PlateShape.THIN_WALL, PlateShape.FIN, PlateShape.WING, PlateShape.ROUND_PILLAR)) {
            assertSame(shape.sides(Direction.WEST, Half.TOP), WindowSides.of(shape, Direction.WEST, Half.TOP), shape.toString());
        }
    }

    /** The black ribs of 2026-12-25: a packed normal longer than 1 wraps Sodium's brightness round to nought. */
    @Test
    void aPackedNormalIsNeverLongerThanOne() {
        for (int width = com.voidreclaimer.hull.DomeShape.LEAST; width <= com.voidreclaimer.hull.DomeShape.MOST; width += 2) {
            for (com.voidreclaimer.hull.DomeShape.Cell cell : com.voidreclaimer.hull.DomeShape.of(width).cells().values()) {
                for (com.voidreclaimer.hull.DomeShape.Part part : cell.parts()) {
                    int packed = WindowSides.packed(part.nx(), part.ny(), part.nz());
                    double x = (byte) packed / 127.0;
                    double y = (byte) (packed >> 8) / 127.0;
                    double z = (byte) (packed >> 16) / 127.0;
                    double length = x * x + y * y + z * z;
                    assertTrue(length <= 1 + 1e-6 && length > 0.95, "a side of a dome " + width + " wide faces with a length of " + length);
                }
            }
        }
    }
}
