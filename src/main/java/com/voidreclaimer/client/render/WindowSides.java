package com.voidreclaimer.client.render;

import com.voidreclaimer.hull.PlateShape;
import com.voidreclaimer.hull.ShapedBlock;
import com.voidreclaimer.hull.Window;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * The flat sides a {@link Window} is drawn with, before it is known which edges have steel: a cube's, a cut shape's or a thin pane's. All shared.
 *
 * <p>A slope is one sheet of glass and not a wedge: its slant, and the triangles that close the end of a row, each seen from both sides. Its foot and
 * its back are left out, or a canopy would be a flight of glass steps from the seat under it. It still stops a body as the wedge does.
 */
final class WindowSides {
    /** Where a pane's two faces are, from the middle of the block outward: a sixteenth each way. */
    private static final float THIN = 7 / 16f;
    private static final float THICK = 9 / 16f;
    /** By which of the four arms there are, in the order of {@link Direction#get2DDataValue}. */
    private static final AtomicReferenceArray<List<PlateShape.Side>> PANES = new AtomicReferenceArray<>(16);
    private static final List<PlateShape.Side> CUBE = java.util.Arrays.stream(Direction.values()).map(CoverFrameModel::whole).toList();

    /** By shape, facing and half. */
    private static final AtomicReferenceArray<List<PlateShape.Side>> SHAPES = new AtomicReferenceArray<>(PlateShape.values().length * 8);

    private WindowSides() {}

    /** The sides of a window; the same list for every state of the same shape. */
    static List<PlateShape.Side> of(BlockState state) {
        PlateShape shape = ShapedBlock.shape(state);
        if (shape != null) {
            return of(shape, state.getValue(ShapedBlock.FACING), state.getValue(ShapedBlock.HALF));
        }
        if (!(state.getBlock() instanceof IronBarsBlock)) {
            return CUBE;
        }
        int arms = bit(state.getValue(IronBarsBlock.SOUTH), Direction.SOUTH) | bit(state.getValue(IronBarsBlock.WEST), Direction.WEST)
                | bit(state.getValue(IronBarsBlock.NORTH), Direction.NORTH) | bit(state.getValue(IronBarsBlock.EAST), Direction.EAST);
        List<PlateShape.Side> made = PANES.get(arms);
        if (made == null) {
            PANES.compareAndSet(arms, null, pane(arms));
            made = PANES.get(arms);
        }
        return made;
    }

    static List<PlateShape.Side> of(PlateShape shape, Direction facing, Half half) {
        int key = (shape.ordinal() * 4 + facing.get2DDataValue()) * 2 + half.ordinal();
        List<PlateShape.Side> made = SHAPES.get(key);
        if (made == null) {
            SHAPES.compareAndSet(key, null, sheet(shape.sides(facing, half)));
            made = SHAPES.get(key);
        }
        return made;
    }

    /** The sides as one sheet of glass, when a slant is all there is between the shape's full sides; any other shape's as they are. */
    private static List<PlateShape.Side> sheet(List<PlateShape.Side> sides) {
        List<PlateShape.Side> slants = sides.stream().filter(side -> side.on() == null).toList();
        if (slants.isEmpty() || slants.stream().anyMatch(WindowSides::straight) || sides.stream().noneMatch(WindowSides::whole)) {
            return sides;
        }
        List<PlateShape.Side> out = new ArrayList<>();
        for (PlateShape.Side side : sides) {
            if (side.on() == null || slants.stream().noneMatch(slant -> slant.nx() * side.nx() + slant.ny() * side.ny() + slant.nz() * side.nz() < -1e-3f)) {
                out.add(side);
                out.add(back(side));
            }
        }
        return List.copyOf(out);
    }

    private static boolean straight(PlateShape.Side side) {
        return Math.max(Math.abs(side.nx()), Math.max(Math.abs(side.ny()), Math.abs(side.nz()))) > 0.999f;
    }

    /** Whether it is a full side of the block. */
    private static boolean whole(PlateShape.Side side) {
        if (side.on() == null || side.count() != 4) {
            return false;
        }
        for (int i = 0; i < 4; i++) {
            float along = 0;
            for (int axis = 0; axis < 3; axis++) {
                along += Math.abs(side.corners()[3 * ((i + 1) % 4) + axis] - side.corners()[3 * i + axis]);
            }
            if (along < 0.999f) {
                return false;
            }
        }
        return true;
    }

    /** The same side seen from behind. */
    private static PlateShape.Side back(PlateShape.Side side) {
        int count = side.count();
        float[] corners = new float[3 * count];
        for (int i = 0; i < count; i++) {
            System.arraycopy(side.corners(), 3 * i, corners, 3 * (count - 1 - i), 3);
        }
        return new PlateShape.Side(corners, -side.nx(), -side.ny(), -side.nz(), side.on());
    }

    /** A post in the middle with an arm to each side that has one; two arms in line make one flat face with the post. */
    static List<PlateShape.Side> pane(int arms) {
        List<PlateShape.Side> out = new ArrayList<>();
        for (Direction way : Direction.Plane.HORIZONTAL) {
            Direction right = way.getClockWise();
            boolean before = arm(arms, right.getOpposite());
            boolean after = arm(arms, right);
            if (arm(arms, way)) {
                // The arm's end, which the block beside covers, and the faces of the arms across it, one on each side.
                out.add(upright(way, 1, THIN, THICK, way));
                if (before) {
                    out.add(upright(way, THICK, 0, THIN, null));
                }
                if (after) {
                    out.add(upright(way, THICK, THICK, 1, null));
                }
            } else {
                out.add(upright(way, THICK, before ? 0 : THIN, after ? 1 : THICK, null));
            }
        }
        for (Direction up : new Direction[] {Direction.DOWN, Direction.UP}) {
            boolean along = arm(arms, Direction.NORTH) || arm(arms, Direction.SOUTH) || !arm(arms, Direction.WEST) && !arm(arms, Direction.EAST);
            if (along) {
                out.add(flat(up, THIN, arm(arms, Direction.NORTH) ? 0 : THIN, THICK, arm(arms, Direction.SOUTH) ? 1 : THICK));
                if (arm(arms, Direction.WEST)) {
                    out.add(flat(up, 0, THIN, THIN, THICK));
                }
                if (arm(arms, Direction.EAST)) {
                    out.add(flat(up, THICK, THIN, 1, THICK));
                }
            } else {
                out.add(flat(up, arm(arms, Direction.WEST) ? 0 : THIN, THIN, arm(arms, Direction.EAST) ? 1 : THICK, THICK));
            }
        }
        return List.copyOf(out);
    }

    private static int bit(boolean is, Direction way) {
        return is ? 1 << way.get2DDataValue() : 0;
    }

    private static boolean arm(int arms, Direction way) {
        return (arms >> way.get2DDataValue() & 1) != 0;
    }

    /** An upright face looking {@code way}, {@code out} from the middle's far side, from {@code from} to {@code to} along the way to its right (clockwise). */
    private static PlateShape.Side upright(Direction way, float out, float from, float to, Direction on) {
        float[] a = place(way, out, from);
        float[] b = place(way, out, to);
        // Seen from outside, clockwise of the way it looks is to the left: counterclockwise is from there along the foot to the right, then up.
        return new PlateShape.Side(new float[] {b[0], 0, b[1], a[0], 0, a[1], a[0], 1, a[1], b[0], 1, b[1]}, way.getStepX(), 0, way.getStepZ(), on);
    }

    /** The point (x, z) {@code out} along {@code way} and {@code across} along the way clockwise of it, each 0 at the block's far side and 1 at the near. */
    private static float[] place(Direction way, float out, float across) {
        Direction right = way.getClockWise();
        return new float[] {0.5f + way.getStepX() * (out - 0.5f) + right.getStepX() * (across - 0.5f), 0.5f + way.getStepZ() * (out - 0.5f) + right.getStepZ() * (across - 0.5f)};
    }

    private static PlateShape.Side flat(Direction up, float x, float z, float toX, float toZ) {
        float[] corners = up == Direction.UP ? new float[] {x, 1, z, x, 1, toZ, toX, 1, toZ, toX, 1, z} : new float[] {x, 0, toZ, x, 0, z, toX, 0, z, toX, 0, toZ};
        return new PlateShape.Side(corners, 0, up.getStepY(), 0, up);
    }

    /**
     * The way a slanting quad faces, as its vertices keep it. Rounded towards nought, never up: Sodium weighs a quad's light by the squares of these three,
     * and one a hair longer than 1 comes out as a brightness of 256 in full light, which its byte keeps as 0: a black side.
     */
    static int packed(float x, float y, float z) {
        return (int) (x * 127) & 0xFF | ((int) (y * 127) & 0xFF) << 8 | ((int) (z * 127) & 0xFF) << 16;
    }
}
