package com.voidreclaimer.relic;

import com.voidreclaimer.api.relic.RelicShape;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

/**
 * A locked room inside a wreck (wreck-locked-room, {@code RelicDesign.lockedRoom}): a closed space two blocks high with a small cache at
 * its back, behind a door ({@link WreckDoorBlock}) that opens from outside only once the wreck is woken ({@link WreckWake}). Pure: the same
 * blocks and random give the same room, whatever order the blocks come in.
 *
 * <p>It is cut last, out of the finished wreck in the world, so nothing else of the wreck moves for it: the room's own cells are all that
 * differ from the same wreck without one. The whole room, walls and door too, lies in one chunk, so a chunk holds all of it or none: a
 * wreck half made before its design had a room never gets half a room.
 */
public final class LockedRoom {
    /** Added to a wreck's seed for its room's own random, so cutting one draws nothing from the wreck's. */
    public static final long SEED = 0x6c6f_636bL;
    /** How high the room and its doorway are inside: a Mech stands in it. */
    static final int HEIGHT = 2;
    /** The room's inside, across the door and away from it, the biggest tried first. */
    private static final int[][] SIZES = {{3, 3}, {3, 2}, {2, 3}, {2, 2}};
    /** How far a cell looks for wreck on each side of it, to be inside the hull. */
    private static final int INSIDE_REACH = 24;
    /** Of the four sides across the plane, how many need wreck: damage may have opened one. */
    private static final int INSIDE_SIDES = 3;

    private LockedRoom() {}

    /**
     * @param open  the room's empty cells, some of them wreck before
     * @param walls the cells that were empty and are wall now; the rest of the room's walls, floor and ceiling is the wreck as it stood
     * @param door  the lower of the door's two blocks
     * @param out   the way out of the room through the door
     * @param cache where the cache stands, at the back
     */
    public record Cut(List<BlockPos> open, List<BlockPos> walls, BlockPos door, Direction out, BlockPos cache) {}

    /**
     * A room for the wreck of {@code parts} (each block's part; only {@link RelicShape#HULL} and {@link RelicShape#TRIM} may become part of
     * the room, anything else stays as it is), or null if it has no place for one. A place is inside the hull with its door on open floor
     * that a body two blocks tall can fly to from outside the wreck, takes none of {@code clear} (a crawlspace, which must neither be blocked nor lead into the room), and closes off nothing: whatever
     * a body could reach round it before, it still can.
     */
    @Nullable
    public static Cut cut(Map<BlockPos, String> parts, Set<BlockPos> clear, RandomSource random) {
        if (parts.isEmpty()) {
            return null;
        }
        Grid grid = new Grid(parts, clear);
        List<BlockPos> fronts = grid.fronts();
        // Shuffled once: each size then looks at the places in the same order.
        for (int i = fronts.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            BlockPos swap = fronts.get(i);
            fronts.set(i, fronts.get(j));
            fronts.set(j, swap);
        }
        List<Direction> ways = Direction.Plane.HORIZONTAL.stream().toList();
        int turn = random.nextInt(ways.size());
        int shift = random.nextInt(SIZES[0][0]);
        for (int[] size : SIZES) {
            for (BlockPos front : fronts) {
                for (int way = 0; way < ways.size(); way++) {
                    Direction out = ways.get((turn + way) % ways.size());
                    for (int offset = 0; offset < size[0]; offset++) {
                        Cut cut = tryCut(grid, front, out, size[0], size[1], (shift + offset) % size[0]);
                        if (cut != null) {
                            return cut;
                        }
                    }
                }
            }
        }
        return null;
    }

    /** The room behind {@code front}, {@code across} wide with its door {@code offset} blocks from one side, and {@code deep} deep; null if it can't be there. */
    @Nullable
    private static Cut tryCut(Grid grid, BlockPos front, Direction out, int across, int deep, int offset) {
        BlockPos door = front.relative(out.getOpposite());
        Direction side = out.getClockWise();
        BlockPos near = door.relative(out.getOpposite()).relative(side, -offset);
        BlockPos far = near.relative(out.getOpposite(), deep - 1).relative(side, across - 1).above(HEIGHT - 1);
        BlockPos low = BlockPos.min(near, far);
        BlockPos high = BlockPos.max(near, far);
        // One chunk holds all of it.
        if ((low.getX() - 1) >> 4 != (high.getX() + 1) >> 4 || (low.getZ() - 1) >> 4 != (high.getZ() + 1) >> 4) {
            return null;
        }
        List<BlockPos> inside = new ArrayList<>();
        for (BlockPos at : BlockPos.betweenClosed(low, high)) {
            if (!grid.usable(at)) {
                return null;
            }
            inside.add(at.immutable());
        }
        List<BlockPos> walls = new ArrayList<>();
        for (BlockPos at : BlockPos.betweenClosed(low.offset(-1, -1, -1), high.offset(1, 1, 1))) {
            boolean within = at.getX() >= low.getX() && at.getX() <= high.getX() && at.getY() >= low.getY() && at.getY() <= high.getY()
                    && at.getZ() >= low.getZ() && at.getZ() <= high.getZ();
            if (within) {
                continue;
            }
            if (!grid.usable(at)) {
                return null;
            }
            boolean doorway = at.equals(door) || at.equals(door.above());
            if (!doorway && !grid.wreck(at)) {
                walls.add(at.immutable());
            }
        }
        if (grid.closesOff(low, high)) {
            return null;
        }
        // At the back, and not straight in from the door, so it stands in nobody's way.
        int at = offset + 1 < across ? offset + 1 : offset - 1;
        BlockPos cache = near.relative(out.getOpposite(), deep - 1).relative(side, at);
        inside.remove(cache);
        return new Cut(List.copyOf(inside), List.copyOf(walls), door, out, cache);
    }

    /** The wreck as an array over the box round it: a big one has too many blocks to look each up in a map, again and again. */
    private static final class Grid {
        private static final byte EMPTY = 0;
        private static final byte WRECK = 1;
        /** A block that stays: a locker, a seat, the core, a light. */
        private static final byte THING = 2;
        /** An open cell that stays open: a crawlspace. */
        private static final byte CLEAR = 3;

        private final int minX;
        private final int minY;
        private final int minZ;
        private final int sizeX;
        private final int sizeY;
        private final int sizeZ;
        private final byte[] cells;
        private final boolean[] inside;
        /** Where the feet of a body as tall as the room can be, come from outside the wreck. */
        private final boolean[] reached;

        Grid(Map<BlockPos, String> parts, Set<BlockPos> clear) {
            BlockPos low = parts.keySet().iterator().next();
            BlockPos high = low;
            for (BlockPos at : parts.keySet()) {
                low = BlockPos.min(low, at);
                high = BlockPos.max(high, at);
            }
            minX = low.getX();
            minY = low.getY();
            minZ = low.getZ();
            sizeX = high.getX() - minX + 1;
            sizeY = high.getY() - minY + 1;
            sizeZ = high.getZ() - minZ + 1;
            cells = new byte[sizeX * sizeY * sizeZ];
            parts.forEach((at, part) -> cells[index(at.getX(), at.getY(), at.getZ())] =
                    RelicShape.HULL.equals(part) || RelicShape.TRIM.equals(part) ? WRECK : THING);
            for (BlockPos at : clear) {
                if (within(at.getX(), at.getY(), at.getZ())) {
                    cells[index(at.getX(), at.getY(), at.getZ())] = CLEAR;
                }
            }
            inside = new boolean[cells.length];
            findInside();
            reached = new boolean[cells.length];
            findReached();
        }

        private boolean within(int x, int y, int z) {
            return x >= minX && x < minX + sizeX && y >= minY && y < minY + sizeY && z >= minZ && z < minZ + sizeZ;
        }

        private int index(int x, int y, int z) {
            return ((y - minY) * sizeZ + (z - minZ)) * sizeX + (x - minX);
        }

        private byte at(int x, int y, int z) {
            return within(x, y, z) ? cells[index(x, y, z)] : EMPTY;
        }

        /** Every cell with wreck over it, under it and on three of its four sides, each within {@link #INSIDE_REACH}: one sweep a direction. */
        private void findInside() {
            boolean[][] seen = new boolean[Direction.values().length][];
            for (Direction way : Direction.values()) {
                seen[way.ordinal()] = sweep(way);
            }
            for (int i = 0; i < cells.length; i++) {
                int sides = 0;
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    sides += seen[side.ordinal()][i] ? 1 : 0;
                }
                inside[i] = seen[Direction.UP.ordinal()][i] && seen[Direction.DOWN.ordinal()][i] && sides >= INSIDE_SIDES;
            }
        }

        /** Floods in from every open cell on the outside of the wreck's box. */
        private void findReached() {
            int[] queue = new int[cells.length];
            int tail = 0;
            for (int i = 0; i < cells.length; i++) {
                int x = i % sizeX;
                int z = i / sizeX % sizeZ;
                int y = i / sizeX / sizeZ;
                boolean edge = x == 0 || x == sizeX - 1 || y == 0 || y == sizeY - 1 || z == 0 || z == sizeZ - 1;
                if (edge && stands(x + minX, y + minY, z + minZ)) {
                    reached[i] = true;
                    queue[tail++] = i;
                }
            }
            for (int head = 0; head < tail; head++) {
                int x = queue[head] % sizeX + minX;
                int z = queue[head] / sizeX % sizeZ + minZ;
                int y = queue[head] / sizeX / sizeZ + minY;
                for (Direction way : Direction.values()) {
                    int nx = x + way.getStepX();
                    int ny = y + way.getStepY();
                    int nz = z + way.getStepZ();
                    if (within(nx, ny, nz) && !reached[index(nx, ny, nz)] && stands(nx, ny, nz)) {
                        reached[index(nx, ny, nz)] = true;
                        queue[tail++] = index(nx, ny, nz);
                    }
                }
            }
        }

        private boolean stands(int x, int y, int z) {
            for (int up = 0; up < HEIGHT; up++) {
                byte cell = at(x, y + up, z);
                if (cell != EMPTY && cell != CLEAR) {
                    return false;
                }
            }
            return true;
        }

        /** For each cell, whether a block of the wreck lies {@code way} of it within reach. */
        private boolean[] sweep(Direction way) {
            boolean[] seen = new boolean[cells.length];
            int[] away = new int[cells.length];
            // From the far end back, so the next cell that way is always known already.
            for (int a = 0; a < sizeX; a++) {
                int x = minX + (way.getStepX() > 0 ? sizeX - 1 - a : a);
                for (int b = 0; b < sizeY; b++) {
                    int y = minY + (way.getStepY() > 0 ? sizeY - 1 - b : b);
                    for (int c = 0; c < sizeZ; c++) {
                        int z = minZ + (way.getStepZ() > 0 ? sizeZ - 1 - c : c);
                        int here = index(x, y, z);
                        int nx = x + way.getStepX();
                        int ny = y + way.getStepY();
                        int nz = z + way.getStepZ();
                        if (!within(nx, ny, nz)) {
                            away[here] = INSIDE_REACH + 1;
                        } else {
                            int next = index(nx, ny, nz);
                            boolean block = cells[next] == WRECK || cells[next] == THING;
                            away[here] = block ? 1 : Math.min(INSIDE_REACH + 1, away[next] + 1);
                        }
                        seen[here] = away[here] <= INSIDE_REACH;
                    }
                }
            }
            return seen;
        }

        boolean wreck(BlockPos at) {
            return at(at.getX(), at.getY(), at.getZ()) == WRECK;
        }

        /** Whether the room may have this cell: hull or trim, or an empty cell inside the hull. */
        boolean usable(BlockPos at) {
            byte cell = at(at.getX(), at.getY(), at.getZ());
            return cell == WRECK || cell == EMPTY && within(at.getX(), at.getY(), at.getZ()) && inside[index(at.getX(), at.getY(), at.getZ())];
        }

        /** Where a body come from outside can stand before a door: two empty cells inside the hull, over a block of it. In the grid's order. */
        List<BlockPos> fronts() {
            List<BlockPos> fronts = new ArrayList<>();
            for (int y = minY + 1; y < minY + sizeY - 1; y++) {
                for (int z = minZ; z < minZ + sizeZ; z++) {
                    for (int x = minX; x < minX + sizeX; x++) {
                        int here = index(x, y, z);
                        int over = index(x, y + 1, z);
                        if (reached[here] && cells[here] == EMPTY && inside[here] && cells[over] == EMPTY && inside[over] && at(x, y - 1, z) == WRECK) {
                            fronts.add(new BlockPos(x, y, z));
                        }
                    }
                }
            }
            return fronts;
        }

        /**
         * Whether a room with its inside from {@code low} to {@code high} would part cells round it that a body can go between now: looked
         * at within one cell round its walls, so a way that is left only the long way round counts as closed. For a small body, and for
         * one two blocks tall.
         */
        boolean closesOff(BlockPos low, BlockPos high) {
            BlockPos from = low.offset(-2, -2, -2);
            int nx = high.getX() - low.getX() + 5;
            int ny = high.getY() - low.getY() + 5;
            int nz = high.getZ() - low.getZ() + 5;
            for (int tall = 1; tall <= HEIGHT; tall++) {
                int[] before = new int[nx * ny * nz];
                int[] after = new int[nx * ny * nz];
                int i = 0;
                for (int y = 0; y < ny; y++) {
                    for (int z = 0; z < nz; z++) {
                        for (int x = 0; x < nx; x++, i++) {
                            before[i] = fits(from, x, y, z, nx, ny, nz, tall, false) ? 0 : -1;
                            after[i] = fits(from, x, y, z, nx, ny, nz, tall, true) ? 0 : -1;
                        }
                    }
                }
                int groups = label(before, nx, ny, nz);
                label(after, nx, ny, nz);
                int[] now = new int[groups + 1];
                for (int cell = 0; cell < before.length; cell++) {
                    if (after[cell] <= 0) {
                        continue;
                    }
                    int group = before[cell];
                    if (now[group] == 0) {
                        now[group] = after[cell];
                    } else if (now[group] != after[cell]) {
                        return true;
                    }
                }
            }
            return false;
        }

        /** Whether a body {@code tall} blocks high can be with its feet in this cell of the box, now or with the room there. */
        private boolean fits(BlockPos from, int x, int y, int z, int nx, int ny, int nz, int tall, boolean room) {
            for (int up = 0; up < tall; up++) {
                byte cell = at(from.getX() + x, from.getY() + y + up, from.getZ() + z);
                // The room with its walls is all of the box but its outer layer.
                boolean taken = room && x > 0 && x < nx - 1 && y + up > 0 && y + up < ny - 1 && z > 0 && z < nz - 1;
                if (taken || cell != EMPTY && cell != CLEAR) {
                    return false;
                }
            }
            return true;
        }

        /** Numbers each group of joined cells from 1, where a cell is 0 to begin with; the rest stay -1. Returns how many groups. */
        private static int label(int[] cells, int nx, int ny, int nz) {
            int groups = 0;
            int[] queue = new int[cells.length];
            for (int start = 0; start < cells.length; start++) {
                if (cells[start] != 0) {
                    continue;
                }
                cells[start] = ++groups;
                int head = 0;
                int tail = 0;
                queue[tail++] = start;
                while (head < tail) {
                    int cell = queue[head++];
                    int x = cell % nx;
                    int z = cell / nx % nz;
                    int y = cell / nx / nz;
                    tail = join(cells, queue, tail, x > 0, cell - 1, groups);
                    tail = join(cells, queue, tail, x < nx - 1, cell + 1, groups);
                    tail = join(cells, queue, tail, z > 0, cell - nx, groups);
                    tail = join(cells, queue, tail, z < nz - 1, cell + nx, groups);
                    tail = join(cells, queue, tail, y > 0, cell - nx * nz, groups);
                    tail = join(cells, queue, tail, y < ny - 1, cell + nx * nz, groups);
                }
            }
            return groups;
        }

        private static int join(int[] cells, int[] queue, int tail, boolean there, int cell, int group) {
            if (there && cells[cell] == 0) {
                cells[cell] = group;
                queue[tail] = cell;
                return tail + 1;
            }
            return tail;
        }
    }
}
