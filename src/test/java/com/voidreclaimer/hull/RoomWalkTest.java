package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;

/**
 * The walk of {@link AirlockRoom} reads the same blocks in the same order, and finds the same, as the walk it took the place of, kept here as
 * {@link #before}, which held its blocks in hash sets. The game itself is not started: a block is a shape, a way out, or a place not to go.
 */
class RoomWalkTest {
    private record Cell(VoxelShape shape, int not) {
        static Cell of(double x0, double y0, double z0, double x1, double y1, double z1) {
            return new Cell(Shapes.box(x0, y0, z0, x1, y1, z1), 0);
        }
    }

    private static final Cell AIR = new Cell(Shapes.empty(), 0);
    private static final Cell FULL = new Cell(Shapes.block(), 0);
    private static final Cell DOOR = new Cell(Shapes.empty(), RoomWalk.WAY);
    private static final Cell OUTSIDE = new Cell(Shapes.empty(), RoomWalk.OUTSIDE);
    private static final Cell NOT_LOADED = new Cell(Shapes.empty(), RoomWalk.NOT_LOADED);
    /** Half blocks, panels on each side, a pane through the middle and a post. */
    private static final List<Cell> ODD = List.of(Cell.of(0, 0, 0, 1, 0.5, 1), Cell.of(0, 0.5, 0, 1, 1, 1), Cell.of(0, 0, 0, 0.125, 1, 1), Cell.of(0.875, 0, 0, 1, 1, 1),
            Cell.of(0, 0, 0, 1, 1, 0.125), Cell.of(0, 0, 0.875, 1, 1, 1), Cell.of(0, 0, 0.4, 1, 1, 0.6), Cell.of(0.4, 0, 0.4, 0.6, 1, 0.6), DOOR);

    /** Blocks where they were put, and the same one everywhere else. */
    private record Grid(Map<BlockPos, Cell> cells, Cell rest) {
        Cell at(BlockPos pos) {
            return cells.getOrDefault(pos, rest);
        }
    }

    /** What a walk came to: how it ended, the ways out, and each block it read, a place and then the way it came to it. */
    private record Walked(int end, Set<BlockPos> doors, LongArrayList read) {}

    private static Walked now(Grid grid, BlockPos from, int most) {
        LongArrayList read = new LongArrayList();
        RoomWalk walk = new RoomWalk();
        int end = walk.run(from, AirlockRoom.leaves(grid.at(from).shape), most, (to, way) -> {
            read.add(to.asLong());
            read.add(way.ordinal());
            Cell cell = grid.at(to);
            return cell.not != 0 ? cell.not : AirlockRoom.stopsEntering(cell.shape, way) ? RoomWalk.WALL : AirlockRoom.leaves(cell.shape);
        });
        assertEquals(new HashSet<>(walk.doors()).size(), walk.doors().size(), "a way out is listed twice");
        return new Walked(end, new HashSet<>(walk.doors()), read);
    }

    /** The walk as it was until 2026-12-26. {@code room} is filled with the blocks of the room. */
    private static Walked before(Grid grid, BlockPos panel, int most, Set<BlockPos> room) {
        LongArrayList read = new LongArrayList();
        Set<BlockPos> doors = new HashSet<>();
        Deque<BlockPos> next = new ArrayDeque<>();
        room.add(panel);
        next.add(panel);
        while (!next.isEmpty()) {
            BlockPos at = next.poll();
            VoxelShape here = grid.at(at).shape;
            for (Direction way : Direction.values()) {
                BlockPos to = at.relative(way);
                if (room.contains(to) || doors.contains(to) || AirlockRoom.stopsLeaving(here, way)) {
                    continue;
                }
                read.add(to.asLong());
                read.add(way.ordinal());
                Cell cell = grid.at(to);
                if (cell == OUTSIDE) {
                    return new Walked(RoomWalk.OPEN, doors, read);
                }
                if (cell == NOT_LOADED) {
                    return new Walked(RoomWalk.UNLOADED, doors, read);
                }
                if (cell == DOOR) {
                    doors.add(to);
                } else if (!AirlockRoom.stopsEntering(cell.shape, way)) {
                    if (room.size() >= most) {
                        return new Walked(RoomWalk.OPEN, doors, read);
                    }
                    room.add(to);
                    next.add(to);
                }
            }
        }
        return new Walked(RoomWalk.CLOSED, doors, read);
    }

    /** Both walks agree at this most; how it ended. */
    private static int same(Grid grid, BlockPos from, int most, String what) {
        Walked was = before(grid, from, most, new HashSet<>());
        Walked is = now(grid, from, most);
        assertEquals(was.end, is.end, what + ", at most " + most + ", ends");
        assertEquals(was.doors, is.doors, what + ", at most " + most + ", has the ways out");
        assertTrue(was.read.equals(is.read), what + ", at most " + most + ", reads other blocks or in another order: " + was.read.size() / 2 + " before, " + is.read.size() / 2 + " now");
        return is.end;
    }

    @Test
    void randomRoomsAreFoundAsBefore() {
        Random random = new Random(1226);
        Map<Integer, Integer> ends = new TreeMap<>();
        int withDoors = 0;
        for (int seed = 0; seed < 4000; seed++) {
            // Round the corner where eight sections meet, by the world's middle and far from it on either side.
            BlockPos middle = new BlockPos(16 * (random.nextInt(5) - 2) * (seed % 3 == 0 ? 100_000 : 1), 16 * (random.nextInt(9) - 4), 16 * (random.nextInt(5) - 2) * (seed % 3 == 1 ? 100_000 : 1));
            int x = 1 + random.nextInt(7);
            int y = 1 + random.nextInt(5);
            int z = 1 + random.nextInt(7);
            double full = random.nextDouble() * 0.5;
            double odd = random.nextDouble() * 0.5;
            double hole = random.nextInt(3) == 0 ? 0.02 : 0;
            double door = random.nextDouble() * 0.05;
            Map<BlockPos, Cell> cells = new HashMap<>();
            for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-x - 1, -y - 1, -z - 1), middle.offset(x + 1, y + 1, z + 1))) {
                BlockPos in = pos.subtract(middle);
                boolean wall = Math.abs(in.getX()) > x || Math.abs(in.getY()) > y || Math.abs(in.getZ()) > z;
                double roll = random.nextDouble();
                cells.put(pos.immutable(), wall ? roll < hole ? AIR : roll < hole + door ? DOOR : FULL
                        : roll < odd ? ODD.get(random.nextInt(ODD.size())) : roll < odd + full * (1 - odd) ? FULL : AIR);
            }
            Grid grid = new Grid(cells, List.of(AIR, OUTSIDE, NOT_LOADED).get(random.nextInt(3)));
            BlockPos from = middle.offset(random.nextInt(2 * x + 1) - x, random.nextInt(2 * y + 1) - y, random.nextInt(2 * z + 1) - z);
            String what = "room " + seed + " from " + from;
            int end = same(grid, from, AirlockRoom.MOST, what);
            ends.merge(end, 1, Integer::sum);
            if (end == RoomWalk.CLOSED) {
                Set<BlockPos> room = new HashSet<>();
                withDoors += before(grid, from, AirlockRoom.MOST, room).doors.isEmpty() ? 0 : 1;
                assertEquals(RoomWalk.CLOSED, same(grid, from, room.size(), what));
                if (room.size() > 1) {
                    assertEquals(RoomWalk.OPEN, same(grid, from, room.size() - 1, what));
                }
            }
        }
        assertTrue(ends.size() == 3 && ends.values().stream().allMatch(count -> count > 300) && withDoors > 300, "the rooms are too much alike: " + ends + ", with doors " + withDoors);
    }

    /** A corridor as long as the walk goes, along each axis, from its end and its middle: closed with a door at each end, and open once it is a block longer. */
    @Test
    void aLongCorridorIsFoundToTheLastBlock() {
        for (Direction.Axis axis : Direction.Axis.values()) {
            for (int length : new int[] {AirlockRoom.MOST - 1, AirlockRoom.MOST, AirlockRoom.MOST + 1}) {
                // The game's own packed places hold 4,096 blocks of height, so a corridor straight up is shorter.
                int blocks = axis == Direction.Axis.Y ? length - AirlockRoom.MOST + 2000 : length;
                int most = axis == Direction.Axis.Y ? 2000 : AirlockRoom.MOST;
                BlockPos low = new BlockPos(-5, -1000, -3);
                Map<BlockPos, Cell> cells = new HashMap<>();
                for (int i = 0; i < blocks; i++) {
                    cells.put(low.relative(axis, i), AIR);
                }
                cells.put(low.relative(axis, -1), DOOR);
                cells.put(low.relative(axis, blocks), DOOR);
                Grid grid = new Grid(cells, FULL);
                for (int start : new int[] {0, blocks / 2, blocks - 1}) {
                    int end = same(grid, low.relative(axis, start), most, "a corridor of " + blocks + " along " + axis + " from " + start);
                    assertEquals(blocks <= most ? RoomWalk.CLOSED : RoomWalk.OPEN, end, "a corridor of " + blocks + " along " + axis);
                }
            }
        }
    }

    /** A cube of the most there may be is closed; with one block more it is not, and open space never is. */
    @Test
    void aWideRoomIsFoundToTheCap() {
        BlockPos low = new BlockPos(-9, 57, -20);
        Map<BlockPos, Cell> cells = new HashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(low, low.offset(15, 15, 15))) {
            cells.put(pos.immutable(), AIR);
        }
        assertEquals(RoomWalk.CLOSED, same(new Grid(cells, FULL), low, AirlockRoom.MOST, "a cube"));
        cells.put(low.offset(16, 3, 3), AIR);
        assertEquals(RoomWalk.OPEN, same(new Grid(cells, FULL), low, AirlockRoom.MOST, "a cube and one more"));
        assertEquals(RoomWalk.OPEN, same(new Grid(Map.of(), AIR), low, AirlockRoom.MOST, "open space"));
    }

    /** A room of {@code x} by {@code y} by {@code z} from the origin in walls a block thick, open space all round, with these blocks of it knocked out. */
    private static Grid room(int x, int y, int z, BlockPos... out) {
        Map<BlockPos, Cell> cells = new HashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(-1, -1, -1, x, y, z)) {
            boolean inside = pos.getX() >= 0 && pos.getX() < x && pos.getY() >= 0 && pos.getY() < y && pos.getZ() >= 0 && pos.getZ() < z;
            cells.put(pos.immutable(), inside ? AIR : FULL);
        }
        for (BlockPos pos : out) {
            cells.put(pos, AIR);
        }
        return new Grid(cells, AIR);
    }

    /** The hole the walk names, "closed" or null. */
    private static Object hole(Grid grid) {
        RoomWalk walk = new RoomWalk();
        RoomWalk.Look look = (to, way) -> {
            Cell cell = grid.at(to);
            return cell.not != 0 ? cell.not : AirlockRoom.stopsEntering(cell.shape, way) ? RoomWalk.WALL : AirlockRoom.leaves(cell.shape);
        };
        return walk.run(BlockPos.ZERO, AirlockRoom.leaves(grid.at(BlockPos.ZERO).shape), AirlockRoom.MOST, look) == RoomWalk.CLOSED ? "closed " + walk.size() : walk.hole(look);
    }

    /** Wherever one block is out of a wall, that block is named; of a hole two long, one of the two; a side missing altogether has no one hole. */
    @Test
    void theHoleInAWallIsNamed() {
        assertEquals("closed 60", hole(room(5, 3, 4)));
        int tried = 0;
        for (BlockPos pos : BlockPos.betweenClosed(-1, -1, -1, 5, 3, 4)) {
            boolean x = pos.getX() == -1 || pos.getX() == 5, y = pos.getY() == -1 || pos.getY() == 3, z = pos.getZ() == -1 || pos.getZ() == 4;
            if ((x ? 1 : 0) + (y ? 1 : 0) + (z ? 1 : 0) == 1) {
                BlockPos out = pos.immutable();
                assertEquals(out, hole(room(5, 3, 4, out)), "the hole at " + out);
                tried++;
            }
        }
        assertEquals(2 * (5 * 3 + 5 * 4 + 3 * 4), tried);
        BlockPos low = new BlockPos(5, 1, 1), high = new BlockPos(5, 2, 1);
        assertTrue(List.of(low, high).contains(hole(room(5, 3, 4, low, high))), "a hole two blocks high is named as " + hole(room(5, 3, 4, low, high)));
        BlockPos[] side = BlockPos.betweenClosedStream(5, 0, 0, 5, 2, 3).map(BlockPos::immutable).toArray(BlockPos[]::new);
        Object none = hole(room(5, 3, 4, side));
        assertTrue(none == null || ((BlockPos) none).getX() == 5, "a room with a side missing names " + none);
    }
}
