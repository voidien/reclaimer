package com.voidreclaimer.hull;

import com.voidreclaimer.hull.air.AirVentBlock;
import com.voidreclaimer.registry.ModBlocks;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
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
        RoomWalk walk = new RoomWalk();
        int found = walk.run(panel, start(level, panel, level.getBlockState(panel)), most, new Reader(level));
        return switch (found) {
            case RoomWalk.CLOSED -> new Found(true, true, ways(level, panel, walk.doors()));
            case RoomWalk.UNLOADED -> new Found(false, false, List.of());
            default -> OPEN;
        };
    }

    /**
     * What one look at the room round an Air Vent found ({@link #vented}).
     *
     * @param loaded as {@link Found#loaded}
     * @param closed as {@link Found#closed}
     * @param size   how many blocks of room there are, if it is closed
     * @param vents  the Air Vents it came to, the nearest first and never the one it started from: all of them in a closed room
     * @param hole   where a room that isn't closed lets out, or null if no one place does
     */
    public record Vented(boolean loaded, boolean closed, int size, List<BlockPos> vents, @Nullable BlockPos hole) {}

    /** The room of the Air Vent at {@code from}. {@code stands} is its state, which may be gone from the level already: it closes what is behind it. */
    public static Vented vented(Level level, BlockPos from, BlockState stands) {
        RoomWalk walk = new RoomWalk();
        List<BlockPos> vents = new ArrayList<>();
        Reader reader = new Reader(level) {
            @Override
            public int into(BlockPos.MutableBlockPos to, Direction moving) {
                int found = super.into(to, moving);
                if (found >= 0 && metAVent()) {
                    vents.add(to.immutable());
                }
                return found;
            }
        };
        return switch (walk.run(from, start(level, from, stands), MOST, reader)) {
            case RoomWalk.CLOSED -> new Vented(true, true, walk.size(), List.copyOf(vents), null);
            case RoomWalk.UNLOADED -> new Vented(false, false, 0, List.copyOf(vents), null);
            default -> new Vented(true, false, 0, List.copyOf(vents), walk.hole(new Reader(level)));
        };
    }

    /**
     * What the walk reads of a level. Nothing changes during one look, so it keeps what it would be told again at the next block: the chunk it
     * last read in, which was loaded and stays so, and what the tags say of each state it met.
     */
    private static class Reader implements RoomWalk.Look {
        private static final int BY_SHAPE = Integer.MIN_VALUE;

        private final Level level;
        private LevelChunk chunk;
        private int chunkX;
        private int chunkZ;
        private final Reference2IntOpenHashMap<BlockState> kinds = new Reference2IntOpenHashMap<>();
        private BlockState met;
        private int kind;

        Reader(Level level) {
            this.level = level;
        }

        @Override
        public int into(BlockPos.MutableBlockPos to, Direction moving) {
            if (level.isOutsideBuildHeight(to)) {
                return RoomWalk.OUTSIDE;
            }
            int x = SectionPos.blockToSectionCoord(to.getX());
            int z = SectionPos.blockToSectionCoord(to.getZ());
            if (chunk == null || x != chunkX || z != chunkZ) {
                if (!level.isLoaded(to)) {
                    return RoomWalk.NOT_LOADED;
                }
                chunk = level.getChunk(x, z);
                chunkX = x;
                chunkZ = z;
            }
            BlockState state = chunk.getBlockState(to);
            if (state != met) {
                met = state;
                kind = kinds.computeIfAbsent(state, Reader::kind);
            }
            if (kind != BY_SHAPE) {
                return kind;
            }
            VoxelShape shape = state.getCollisionShape(level, to, CollisionContext.empty());
            return shape == Shapes.block() || stopsEntering(shape, moving) ? RoomWalk.WALL : leaves(shape);
        }

        /** Whether the block it last looked at is an Air Vent. */
        boolean metAVent() {
            return met != null && met.getBlock() instanceof AirVentBlock;
        }

        /** What the look comes to for every block of this state, wherever it is, or {@link #BY_SHAPE}. */
        private static int kind(BlockState state) {
            if (isWay(state)) {
                return RoomWalk.WAY;
            }
            return state.is(ModBlocks.NEVER_AIRTIGHT) ? 0 : state.is(ModBlocks.AIRTIGHT) ? RoomWalk.WALL : BY_SHAPE;
        }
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

    /** The faces the panel's own block stops a body leaving by: none if a pack says it never closes a room. */
    private static int start(Level level, BlockPos panel, BlockState stands) {
        return stands.is(ModBlocks.NEVER_AIRTIGHT) ? 0 : leaves(stands.getCollisionShape(level, panel, CollisionContext.empty()));
    }

    /** The faces a block of this shape stops a body leaving by, a bit for each {@link Direction}. */
    static int leaves(VoxelShape shape) {
        int stops = 0;
        if (!shape.isEmpty()) {
            for (Direction way : Direction.values()) {
                stops |= stopsLeaving(shape, way) ? 1 << way.ordinal() : 0;
            }
        }
        return stops;
    }

    private static List<List<BlockPos>> ways(Level level, BlockPos panel, List<BlockPos> doors) {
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
