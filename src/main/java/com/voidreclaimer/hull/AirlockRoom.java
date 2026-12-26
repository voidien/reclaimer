package com.voidreclaimer.hull;

import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The room round an Airlock Panel, found by looking: every block a body could move through from the panel, as far as the walls and our own
 * doors ({@link HullDoors}), open or shut. What the tag {@code airtight} holds is wall whatever its shape (a dome's glass, no block of which
 * fills a face), and what {@code never_airtight} holds never is, not even a door of ours. Doors that touch are one way out: a double door, or
 * two Sliding Hatch doors that meet in the middle.
 */
public final class AirlockRoom {
    /** The most blocks of room it looks through: more is no airlock, or the room is open to space. */
    public static final int MOST = 4096;

    /**
     * @param loaded whether all of it was there to look at: false if it reaches into a chunk that isn't loaded, and then nothing else is known
     * @param closed whether the walls and doors close it, within {@link #MOST} blocks
     * @param ways   the ways out, the nearest to the panel first; each the doors that make it, one block for a door
     */
    public record Found(boolean loaded, boolean closed, List<List<BlockPos>> ways) {
        /** Whether it is an airlock: closed, with two ways out or more. */
        public boolean isAirlock() {
            return closed && ways.size() >= 2;
        }
    }

    /** No closed room: it is open to space, or bigger than the walk goes; the two can't be told apart. */
    public static final Found OPEN = new Found(true, false, List.of());

    private AirlockRoom() {}

    public static Found around(Level level, BlockPos panel) {
        return around(level, panel, MOST);
    }

    /** {@link #around(Level, BlockPos)} through at most {@code most} blocks. */
    public static Found around(Level level, BlockPos panel, int most) {
        Set<BlockPos> room = new HashSet<>();
        Set<BlockPos> doors = new HashSet<>();
        Deque<BlockPos> next = new ArrayDeque<>();
        room.add(panel.immutable());
        next.add(panel.immutable());
        while (!next.isEmpty()) {
            BlockPos at = next.poll();
            BlockState stands = level.getBlockState(at);
            VoxelShape here = stands.is(ModBlocks.NEVER_AIRTIGHT) ? Shapes.empty() : stands.getCollisionShape(level, at, CollisionContext.empty());
            for (Direction way : Direction.values()) {
                BlockPos to = at.relative(way);
                if (room.contains(to) || doors.contains(to) || stopsLeaving(here, way)) {
                    continue;
                }
                if (level.isOutsideBuildHeight(to)) {
                    return OPEN;
                }
                if (!level.isLoaded(to)) {
                    return new Found(false, false, List.of());
                }
                BlockState state = level.getBlockState(to);
                if (isWay(state)) {
                    doors.add(to);
                } else if (state.is(ModBlocks.NEVER_AIRTIGHT)
                        || !state.is(ModBlocks.AIRTIGHT) && !stopsEntering(state.getCollisionShape(level, to, CollisionContext.empty()), way)) {
                    if (room.size() >= most) {
                        return OPEN;
                    }
                    room.add(to);
                    next.add(to);
                }
            }
        }
        return new Found(true, true, ways(level, panel, doors));
    }

    /** Whether it is a way out: a door of ours, but for one a pack says never closes a room. */
    private static boolean isWay(BlockState state) {
        return HullDoors.isHullDoor(state) && !state.is(ModBlocks.NEVER_AIRTIGHT);
    }

    /** Whether a block's shape fills the whole face a body moving {@code way} would pass, wherever in the block it stands. */
    private static boolean spans(VoxelShape shape, Direction way) {
        if (shape.isEmpty()) {
            return false;
        }
        for (Direction.Axis axis : Direction.Axis.values()) {
            if (axis != way.getAxis() && (shape.min(axis) > 1e-4 || shape.max(axis) < 1 - 1e-4)) {
                return false;
            }
        }
        return true;
    }

    private static boolean touches(VoxelShape shape, Direction side) {
        return side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? shape.max(side.getAxis()) >= 1 - 1e-4 : shape.min(side.getAxis()) <= 1e-4;
    }

    /** A block that only lines its far side, as a panel on the wall behind it, leaves room before it. */
    static boolean stopsEntering(VoxelShape shape, Direction way) {
        return spans(shape, way) && (touches(shape, way.getOpposite()) || !touches(shape, way));
    }

    static boolean stopsLeaving(VoxelShape shape, Direction way) {
        return spans(shape, way) && touches(shape, way);
    }

    private static List<List<BlockPos>> ways(Level level, BlockPos panel, Set<BlockPos> doors) {
        List<List<BlockPos>> ways = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        List<BlockPos> nearest = new ArrayList<>(doors);
        nearest.sort(Comparator.<BlockPos>comparingDouble(at -> at.distSqr(panel)).thenComparing(Comparator.naturalOrder()));
        for (BlockPos door : nearest) {
            if (!seen.contains(door)) {
                List<BlockPos> touching = DoorGroups.flood(door, at -> {
                    List<BlockPos> joined = new ArrayList<>(6);
                    for (Direction side : Direction.values()) {
                        BlockPos to = at.relative(side);
                        if (level.isLoaded(to) && isWay(level.getBlockState(to))) {
                            joined.add(to);
                        }
                    }
                    return joined;
                }, MOST);
                seen.addAll(touching);
                ways.add(oneEach(level, touching));
            }
        }
        return ways;
    }

    /** Of the blocks of some doors, one for each door. */
    private static List<BlockPos> oneEach(Level level, List<BlockPos> blocks) {
        List<BlockPos> doors = new ArrayList<>();
        Set<BlockPos> taken = new HashSet<>();
        for (BlockPos at : blocks) {
            if (!taken.add(at)) {
                continue;
            }
            BlockState state = level.getBlockState(at);
            MovingDoor moving = MovingDoor.of(state);
            if (moving != null) {
                taken.addAll(moving.door(level, at));
            } else if (state.getBlock() instanceof DoorBlock) {
                taken.add(state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? at.above() : at.below());
            }
            doors.add(at);
        }
        return doors;
    }
}
