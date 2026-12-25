package com.voidreclaimer.hull;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Something thin made as if it lay on a floor, put on any of the six faces. {@code facing} points away from what it lies on; the ways are the
 * ones a block state file turns a model (x 180 for a ceiling, x 90 and then y for a wall), so shapes and clicks agree with what is drawn.
 */
public final class OnFace {
    /** The sides of a thing on a floor, clockwise from the north. */
    static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private OnFace() {}

    /** The quarter turns clockwise, seen from in front, that bring the north side of a thing on {@code facing} round to {@code top}, one of the ways along that face. */
    static int turnTo(Direction facing, Direction top) {
        for (int turn = 0; turn < 4; turn++) {
            if (world(facing, SIDES[turn]) == top) {
                return turn;
            }
        }
        throw new IllegalArgumentException(top + " is not along the face " + facing);
    }

    /** Where {@code local}, a side of the thing as it lies on a floor, points once it is on a face. */
    public static Direction world(Direction facing, Direction local) {
        if (facing == Direction.UP) {
            return local;
        }
        if (facing == Direction.DOWN) {
            return local.getAxis() == Direction.Axis.X ? local : local.getOpposite();
        }
        Direction out = switch (local) {
            case UP -> Direction.NORTH;
            case NORTH -> Direction.DOWN;
            case DOWN -> Direction.SOUTH;
            case SOUTH -> Direction.UP;
            default -> local;
        };
        for (Direction turned = Direction.NORTH; turned != facing; turned = turned.getClockWise()) {
            out = out.getAxis() == Direction.Axis.Y ? out : out.getClockWise();
        }
        return out;
    }

    /** The side of the thing on a floor that points to {@code world} once it is on a face. */
    public static Direction local(Direction facing, Direction world) {
        for (Direction local : Direction.values()) {
            if (world(facing, local) == world) {
                return local;
            }
        }
        throw new IllegalStateException("no side of " + facing + " points " + world);
    }

    /** How far {@code at} is along the face of the block at {@code pos}, 0 to 1, as if on a floor: x to the east, z to the south; y away from it. */
    public static Vec3 local(Direction facing, BlockPos pos, Vec3 at) {
        Vec3 from = at.subtract(Vec3.atCenterOf(pos));
        return new Vec3(0.5 + along(from, world(facing, Direction.EAST)), 0.5 + along(from, facing), 0.5 + along(from, world(facing, Direction.SOUTH)));
    }

    private static double along(Vec3 at, Direction way) {
        return at.x * way.getStepX() + at.y * way.getStepY() + at.z * way.getStepZ();
    }

    /** The box (0 to 1 within a block) of the thing on a floor, once it is on a face. */
    public static AABB turned(Direction facing, AABB floor) {
        return new AABB(turned(facing, new Vec3(floor.minX, floor.minY, floor.minZ)), turned(facing, new Vec3(floor.maxX, floor.maxY, floor.maxZ)));
    }

    /** A point of it (0 to 1 within a block), once it is on a face. */
    public static Vec3 turned(Direction facing, Vec3 floor) {
        return new Vec3(0.5, 0.5, 0.5).add(way(facing, floor.subtract(0.5, 0.5, 0.5)));
    }

    /** Which way {@code floor} points once it is on a face. */
    public static Vec3 way(Direction facing, Vec3 floor) {
        return Vec3.atLowerCornerOf(world(facing, Direction.EAST).getNormal()).scale(floor.x).add(Vec3.atLowerCornerOf(facing.getNormal()).scale(floor.y))
                .add(Vec3.atLowerCornerOf(world(facing, Direction.SOUTH).getNormal()).scale(floor.z));
    }
}
