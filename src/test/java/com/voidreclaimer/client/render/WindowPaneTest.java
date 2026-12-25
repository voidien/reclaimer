package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.client.render.WindowPane.Beside;
import com.voidreclaimer.client.render.WindowPane.Kind;
import com.voidreclaimer.client.render.WindowPane.Piece;
import com.voidreclaimer.hull.PlateShape;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.Half;
import org.junit.jupiter.api.Test;

/** Which edges of a window have steel, and how a side is cut into glass and steel. */
class WindowPaneTest {
    private static final PlateShape.Side FRONT = CoverFrameModel.whole(Direction.SOUTH);

    /** The front of a whole window with whole windows beside it at these places (right and up, two numbers each). */
    private static int front(int... places) {
        List<Beside> around = new ArrayList<>();
        for (int i = 0; i < places.length; i += 2) {
            around.add(new Beside(FRONT, places[i], places[i + 1], 0));
        }
        return WindowPane.mask(FRONT, around);
    }

    private static int edges(int mask) {
        return Integer.bitCount(mask & 0xFFFF);
    }

    private static int corners(int mask) {
        return mask >>> WindowPane.EDGES;
    }

    private static PlateShape.Side slant(PlateShape shape) {
        return shape.sides(Direction.SOUTH, Half.BOTTOM).stream().filter(side -> side.on() == null).findFirst().orElseThrow();
    }

    @Test
    void aWindowAloneHasSteelAllRoundAndOneInTheMiddleOfAPaneNone() {
        assertEquals(4, edges(front()));
        assertEquals(WindowPane.alone(FRONT), front());
        assertEquals(3, edges(front(1, 0)), "the edge between two windows has none");
        assertEquals(0, front(1, 0, -1, 0, 0, 1, 0, -1, 1, 1, 1, -1, -1, 1, -1, -1), "in the middle of three by three");
    }

    @Test
    void theBendOfAnLHasSteelInItsCornerAlone() {
        int bend = front(1, 0, 0, 1);
        assertEquals(2, edges(bend));
        assertEquals(1, Integer.bitCount(corners(bend)), "the corner between the two arms");
        int corner = Integer.numberOfTrailingZeros(corners(bend));
        assertEquals(1f, FRONT.corners()[3 * corner], "at the right");
        assertEquals(1f, FRONT.corners()[3 * corner + 1], "and the top");
        assertEquals(0, corners(front(1, 0, 0, 1, 1, 1)), "filled in, it has none");
    }

    @Test
    void onlyASideInTheSamePlaneGoesOn() {
        assertEquals(4, edges(WindowPane.mask(FRONT, List.of(new Beside(FRONT, 1, 0, 1)))), "a window a block further out");
        assertEquals(4, edges(WindowPane.mask(FRONT, List.of(new Beside(CoverFrameModel.whole(Direction.EAST), 0, 0, 0)))), "round the corner");
        PlateShape.Side half = PlateShape.SLAB.sides(Direction.SOUTH, Half.BOTTOM).stream().filter(side -> side.on() == Direction.SOUTH).findFirst().orElseThrow();
        assertEquals(4, edges(WindowPane.mask(FRONT, List.of(new Beside(half, 1, 0, 0)))), "half as high as the edge");
        assertEquals(3, edges(WindowPane.mask(half, List.of(new Beside(FRONT, 1, 0, 0)))), "but the higher one goes on past the lower one's edge");
    }

    @Test
    void slopesAreOnePaneSideBySideAndUpTheSlant() {
        PlateShape.Side slope = slant(PlateShape.SLOPE);
        assertEquals(0, WindowPane.mask(slope, around(slope, 1, 0, 0, -1, 0, 0, 0, 1, 1, 0, -1, -1, 1, 1, 1, 1, -1, -1, -1, 1, 1, -1, -1, -1)));
        assertEquals(2, edges(WindowPane.mask(slope, around(slope, 1, 0, 0, -1, 0, 0))), "a row of one has steel above and below");
        PlateShape.Side low = slant(PlateShape.LOW_SLOPE);
        PlateShape.Side high = slant(PlateShape.HIGH_SLOPE);
        assertEquals(3, edges(WindowPane.mask(low, List.of(new Beside(high, 0, 0, 1)))), "the halves of a long slope");
        assertEquals(4, edges(WindowPane.mask(slope, List.of(new Beside(low, 0, 1, 1)))), "a bend in the slant is an edge");
    }

    private static List<Beside> around(PlateShape.Side side, int... places) {
        List<Beside> out = new ArrayList<>();
        for (int i = 0; i < places.length; i += 3) {
            out.add(new Beside(side, places[i], places[i + 1], places[i + 2]));
        }
        return out;
    }

    /** However it is cut, the glass and the steel fill the side once: nothing missing, nothing twice. */
    @Test
    void glassAndSteelFillTheSideOnce() {
        for (PlateShape shape : PlateShape.values()) {
            for (PlateShape.Side side : shape.sides(Direction.SOUTH, Half.BOTTOM)) {
                if (!PlateShape.GLAZED.contains(shape) && side.on() != null) {
                    continue; // among them the hollow ends, a stair's or a hollow edge's, which can't be cut so: no window has them
                }
                for (int mask : new int[] {0, WindowPane.alone(side), 1, 0b101, 0b10, 1 << WindowPane.EDGES, 0b110 | 1 << WindowPane.EDGES}) {
                    if ((mask & 0xFFFF) >> side.count() != 0) {
                        continue;
                    }
                    double area = WindowPane.pieces(side, mask).stream().filter(piece -> piece.kind() != Kind.RIVET).mapToDouble(piece -> area(piece.corners())).sum();
                    assertEquals(area(side.corners()), area, 1e-4, shape + " cut by " + Integer.toBinaryString(mask));
                }
            }
        }
    }

    @Test
    void steelIsTwoTexelsWideAndLitFromTheTopLeft() {
        List<Piece> steel = WindowPane.pieces(FRONT, WindowPane.alone(FRONT)).stream().filter(piece -> piece.kind() == Kind.STEEL).toList();
        assertEquals(4, steel.size());
        assertEquals(1 - 0.75 * 0.75, steel.stream().mapToDouble(piece -> area(piece.corners())).sum(), 1e-4);
        for (Piece piece : steel) {
            float x = 0;
            float y = 0;
            for (int i = 0; i < piece.corners().length; i += 3) {
                x += piece.corners()[i] * 3 / piece.corners().length;
                y += piece.corners()[i + 1] * 3 / piece.corners().length;
            }
            assertEquals(x < 0.2 || y > 0.8, piece.lit(), "the strip at " + x + ", " + y);
        }
        assertEquals(4, WindowPane.pieces(FRONT, WindowPane.alone(FRONT)).stream().filter(piece -> piece.kind() == Kind.RIVET).count(), "a rivet a corner");
        assertTrue(WindowPane.pieces(FRONT, 0).stream().allMatch(piece -> piece.kind() == Kind.GLASS));
    }

    static double area(float[] c) {
        double x = 0;
        double y = 0;
        double z = 0;
        for (int i = 3; i + 5 < c.length; i += 3) {
            double ax = c[i] - c[0];
            double ay = c[i + 1] - c[1];
            double az = c[i + 2] - c[2];
            double bx = c[i + 3] - c[0];
            double by = c[i + 4] - c[1];
            double bz = c[i + 5] - c[2];
            x += ay * bz - az * by;
            y += az * bx - ax * bz;
            z += ax * by - ay * bx;
        }
        return Math.sqrt(x * x + y * y + z * z) / 2;
    }
}
