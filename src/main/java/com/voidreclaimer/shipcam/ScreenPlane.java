package com.voidreclaimer.shipcam;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;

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

    /** How a screen hangs: its face and its facing, as the block's two properties. */
    public record Hanging(AttachFace face, Direction facing) {}

    /** Shorter than this, a vector in a plane says no way in it. */
    private static final double NO_WAY = 1.0e-3;

    /**
     * The way out of the picture of a screen placed by look (the owner's idea {@code n1217h-idea-screen-own-frame}): a viewer looking
     * along {@code view} with {@code up} as its own up, both in the frame of the blocks it goes on, lays it on its own floor (facing
     * {@code up}) when it looks down more steeply than {@code flatSine} (the sine of the flat pitch) and on its own ceiling when it looks
     * up as steeply; else it stands on the wall ahead, facing back across the viewer's up. An upright viewer's up is the frame's own.
     */
    public static Direction outByLook(Vec3 view, Direction up, double flatSine) {
        double down = -along(view, up);
        if (down > flatSine) {
            return up;
        }
        if (down < -flatSine) {
            return up.getOpposite();
        }
        Vec3 across = view.add(unit(up).scale(down));
        return Direction.getNearest(-across.x, -across.y, -across.z);
    }

    /**
     * How a screen whose picture faces {@code out} hangs when a viewer looking along {@code view}, with {@code up} as its own up and
     * {@code viewTop} the top of its view, places it (all in the frame of its blocks). Out a side, it stands on that wall, its up edge
     * the frame's up: a wall's edge has no other way. Out the top or the bottom, it lies flat with its up edge as the viewer sees it: on
     * its own floor the far edge, as a map on a table; on its own ceiling the near edge, the top of a view looking up; on its own wall
     * (a floor or a ceiling in the frame, beside a viewer standing on a wall) toward its head. Looking straight at a floor or a ceiling
     * of its own, the top of its view says which edge is up.
     */
    public static Hanging hanging(Direction out, Vec3 view, Direction up, Vec3 viewTop) {
        if (out.getAxis().isHorizontal()) {
            return new Hanging(AttachFace.WALL, out);
        }
        AttachFace face = out == Direction.UP ? AttachFace.FLOOR : AttachFace.CEILING;
        Vec3 top = out == up ? view : out == up.getOpposite() ? view.reverse() : unit(up);
        Vec3 flat = new Vec3(top.x, 0, top.z);
        if (flat.length() < NO_WAY) {
            flat = new Vec3(viewTop.x, 0, viewTop.z);
        }
        return new Hanging(face, flat.length() < NO_WAY ? Direction.NORTH : Direction.getNearest(flat.x, 0, flat.z));
    }

    /** How far {@code v} goes along {@code way}. */
    private static double along(Vec3 v, Direction way) {
        return v.x * way.getStepX() + v.y * way.getStepY() + v.z * way.getStepZ();
    }

    private static Vec3 unit(Direction way) {
        return new Vec3(way.getStepX(), way.getStepY(), way.getStepZ());
    }
}
