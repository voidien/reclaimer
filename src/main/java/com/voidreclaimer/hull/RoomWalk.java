package com.voidreclaimer.hull;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;

/**
 * The walk of {@link AirlockRoom}, over whatever {@link Look} says is there: the block it starts from, then block by block, nearest first,
 * each into its six neighbours in the order of {@link Direction}. A block it has been to is a bit of its 16-block section, so a neighbour it
 * knows costs one bit to pass over and a room of any reach stays small; a section is made when the walk first comes to it. Pure, so it can be
 * unit tested.
 */
final class RoomWalk {
    /** What a walk found: walls and ways out all round, or no closed room (open to space, or over the most), or a place not loaded. */
    static final int CLOSED = 0;
    static final int OPEN = 1;
    static final int UNLOADED = 2;

    /** What a look says of a block that is no room: 0 and up is room. */
    static final int WALL = -1;
    static final int WAY = -2;
    static final int OUTSIDE = -3;
    static final int NOT_LOADED = -4;

    private static final Direction[] SIDES = Direction.values();

    interface Look {
        /**
         * What is at {@code to} for a body that comes to it moving {@code way}: {@link #WALL}, {@link #WAY} (a way out), {@link #OUTSIDE} the
         * build height, {@link #NOT_LOADED}, or room, as the faces its block stops a body leaving by, a bit for each {@link Direction}.
         * {@code to} is good for this call only.
         */
        int into(BlockPos.MutableBlockPos to, Direction way);
    }

    private final Long2ObjectOpenHashMap<long[]> sections = new Long2ObjectOpenHashMap<>();
    private long lastKey;
    private long[] last;
    private final List<BlockPos> doors = new ArrayList<>();
    /** The room's blocks in the order it came to them, and the faces each stops a body leaving by. */
    private long[] room = new long[256];
    private byte[] stops = new byte[256];
    /** The block each was come to from, as its place in {@link #room}; the first is its own. */
    private int[] before = new int[256];
    private int size;
    /** Where the walk was as it gave up on a room that is not closed, as a place in {@link #room}. */
    private int gaveUp = -1;

    /** Walks from {@code from}, whose block stops a body leaving by {@code leaves}, through at most {@code most} blocks. Once for each {@code RoomWalk}. */
    int run(BlockPos from, int leaves, int most, Look look) {
        BlockPos.MutableBlockPos to = new BlockPos.MutableBlockPos();
        mark(from.getX(), from.getY(), from.getZ());
        add(from.asLong(), leaves, 0);
        for (int next = 0; next < size; next++) {
            long at = room[next];
            int shut = stops[next];
            for (Direction way : SIDES) {
                if ((shut & 1 << way.ordinal()) != 0) {
                    continue;
                }
                int x = BlockPos.getX(at) + way.getStepX();
                int y = BlockPos.getY(at) + way.getStepY();
                int z = BlockPos.getZ(at) + way.getStepZ();
                if (marked(x, y, z)) {
                    continue;
                }
                int found = look.into(to.set(x, y, z), way);
                if (found >= 0) {
                    if (size >= most) {
                        gaveUp = next;
                        return OPEN;
                    }
                    mark(x, y, z);
                    add(BlockPos.asLong(x, y, z), found, next);
                } else if (found == WAY) {
                    mark(x, y, z);
                    doors.add(new BlockPos(x, y, z));
                } else if (found == OUTSIDE) {
                    gaveUp = next;
                    return OPEN;
                } else if (found == NOT_LOADED) {
                    return UNLOADED;
                }
            }
        }
        return CLOSED;
    }

    /** The blocks of the ways out it came to, each once. */
    List<BlockPos> doors() {
        return doors;
    }

    /** How many blocks of room it came to, the one it started from too: all of them in a closed room. */
    int size() {
        return size;
    }

    /**
     * Where a walk that found no closed room got out: of the blocks it went through on its way to where it gave up, the one most shut in at the
     * sides, the farthest along of those. A hole a block wide in a wall is shut in on all four. Null where no block on the way has walls on two
     * sides: the room is wide open, or only bigger than the walk goes.
     */
    @Nullable
    BlockPos hole(Look look) {
        BlockPos hole = null;
        int most = 1;
        BlockPos.MutableBlockPos to = new BlockPos.MutableBlockPos();
        for (int at = gaveUp; at > 0; at = before[at]) {
            BlockPos here = BlockPos.of(room[at]);
            Direction.Axis along = Direction.fromDelta(here.getX() - BlockPos.getX(room[before[at]]), here.getY() - BlockPos.getY(room[before[at]]),
                    here.getZ() - BlockPos.getZ(room[before[at]])).getAxis();
            int walls = 0;
            for (Direction side : SIDES) {
                if (side.getAxis() != along && ((stops[at] & 1 << side.ordinal()) != 0 || shuts(look.into(to.setWithOffset(here, side), side)))) {
                    walls++;
                }
            }
            if (walls > most) {
                most = walls;
                hole = here;
            }
        }
        return hole;
    }

    private static boolean shuts(int found) {
        return found == WALL || found == WAY;
    }

    private void add(long at, int leaves, int from) {
        if (size == room.length) {
            room = Arrays.copyOf(room, size * 2);
            stops = Arrays.copyOf(stops, size * 2);
            before = Arrays.copyOf(before, size * 2);
        }
        room[size] = at;
        before[size] = from;
        stops[size++] = (byte) leaves;
    }

    private boolean marked(int x, int y, int z) {
        long[] bits = section(x, y, z);
        int bit = bit(x, y, z);
        return bits != null && (bits[bit >> 6] & 1L << bit) != 0;
    }

    private void mark(int x, int y, int z) {
        long[] bits = section(x, y, z);
        if (bits == null) {
            bits = new long[64];
            sections.put(lastKey, bits);
            last = bits;
        }
        int bit = bit(x, y, z);
        bits[bit >> 6] |= 1L << bit;
    }

    /** The bits of the section a block is in, or null before the walk has marked one there; {@link #lastKey} is its key after. */
    private long[] section(int x, int y, int z) {
        long key = SectionPos.asLong(x >> 4, y >> 4, z >> 4);
        if (key != lastKey || last == null) {
            lastKey = key;
            last = sections.get(key);
        }
        return last;
    }

    /** A block's bit in its section: 4 bits each of y, z and x, from the top. */
    private static int bit(int x, int y, int z) {
        return (y & 15) << 8 | (z & 15) << 4 | x & 15;
    }
}
