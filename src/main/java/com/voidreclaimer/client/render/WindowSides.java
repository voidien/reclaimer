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
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** The flat sides a {@link Window} is drawn with, before it is known which edges have steel: a cube's, a cut shape's or a thin pane's. All shared. */
final class WindowSides {
    /** Where a pane's two faces are, from the middle of the block outward: a sixteenth each way. */
    private static final float THIN = 7 / 16f;
    private static final float THICK = 9 / 16f;
    private static final BooleanProperty[] ARMS = {IronBarsBlock.SOUTH, IronBarsBlock.WEST, IronBarsBlock.NORTH, IronBarsBlock.EAST};
    /** By which of the four arms there are, in the order of {@link Direction#get2DDataValue}. */
    private static final AtomicReferenceArray<List<PlateShape.Side>> PANES = new AtomicReferenceArray<>(16);
    private static final List<PlateShape.Side> CUBE = java.util.Arrays.stream(Direction.values()).map(CoverFrameModel::whole).toList();

    private WindowSides() {}

    /** The sides of a window; the same list for every state of the same shape. */
    static List<PlateShape.Side> of(BlockState state) {
        PlateShape shape = ShapedBlock.shape(state);
        if (shape != null) {
            return shape.sides(state.getValue(ShapedBlock.FACING), state.getValue(ShapedBlock.HALF));
        }
        if (!(state.getBlock() instanceof IronBarsBlock)) {
            return CUBE;
        }
        int arms = 0;
        for (int i = 0; i < 4; i++) {
            arms |= state.getValue(ARMS[i]) ? 1 << i : 0;
        }
        List<PlateShape.Side> made = PANES.get(arms);
        if (made == null) {
            PANES.compareAndSet(arms, null, pane(arms));
            made = PANES.get(arms);
        }
        return made;
    }

    /** A post in the middle with an arm to each side that has one; two arms in line make one flat face with the post. */
    private static List<PlateShape.Side> pane(int arms) {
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
}
