package com.voidreclaimer.shipcam;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.AttachFace;

/**
 * The plane a Video Screen's picture lies in (cam-screen-six-faces; the owner's answer {@code n1217d-camscreen-facing}), with no level in
 * it (unit-tested in {@code ScreenPlaneTest}). A screen's {@code face} says where it hangs: on a wall, its picture facing the horizontal
 * {@code facing} and its up edge up; on a floor (picture facing up) or a ceiling (picture facing down), {@code facing} is the way its
 * picture's up edge points. A cell's column counts to the right of a viewer in front of the picture, its row counts toward the up edge;
 * a floor is seen from above and a ceiling from below, so with one {@code facing} their columns run opposite ways.
 */
public final class ScreenPlane {
    private ScreenPlane() {}

    /**
     * Whether a screen hanging by ({@code face}, {@code facing}) shows the same picture plane as one hanging by ({@code otherFace},
     * {@code otherFacing}), so that the two may join into one picture: both must hang the same way on the same face. Any other pair
     * numbers its cells in another plane or another order, so a join across it would cut a picture from cells that do not line up.
     */
    public static boolean samePicture(AttachFace face, Direction facing, AttachFace otherFace, Direction otherFacing) {
        return face == otherFace && facing == otherFacing;
    }

    /** The way to the right of a viewer in front of the picture: the way its columns count. */
    public static Direction right(AttachFace face, Direction facing) {
        return face == AttachFace.FLOOR ? facing.getClockWise() : facing.getCounterClockWise();
    }

    /** The way the picture's up edge points: the way its rows count. */
    public static Direction up(AttachFace face, Direction facing) {
        return face == AttachFace.WALL ? Direction.UP : facing;
    }

    /** The way out of the picture, toward its viewer. */
    public static Direction out(AttachFace face, Direction facing) {
        return switch (face) {
            case FLOOR -> Direction.UP;
            case CEILING -> Direction.DOWN;
            case WALL -> facing;
        };
    }

    /** How far the block ({@code x}, {@code y}, {@code z}) is along {@code way}: its coordinate on that axis, signed. */
    public static int along(Direction way, int x, int y, int z) {
        return way.getStepX() * x + way.getStepY() * y + way.getStepZ() * z;
    }

    /** The plane column of the block ({@code x}, {@code y}, {@code z}) for a screen of {@code face} and {@code facing}. */
    public static int column(AttachFace face, Direction facing, int x, int y, int z) {
        return along(right(face, facing), x, y, z);
    }

    /** The plane row of the block ({@code x}, {@code y}, {@code z}) for a screen of {@code face} and {@code facing}. */
    public static int row(AttachFace face, Direction facing, int x, int y, int z) {
        return along(up(face, facing), x, y, z);
    }
}
