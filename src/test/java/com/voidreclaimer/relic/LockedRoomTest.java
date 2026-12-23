package com.voidreclaimer.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.relic.RelicShape;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class LockedRoomTest {
    private static final int SEEDS = 300;

    /** A wreck as {@link Relics#build} makes one of a ship design with a crawlspace and heavy parts, at a place of its own in the chunk grid. */
    private record Wreck(Map<BlockPos, String> parts, Set<BlockPos> crawl, LockedRoom.Cut room) {}

    private static Wreck wreck(String design, int minLength, int maxLength, int number) {
        long seed = number * 104_729L ^ ("void_reclaimer:" + design).hashCode();
        WreckLayout layout = WreckLayout.of(new ShipHull(), minLength, maxLength, 0.35f, true, 2, seed);
        BlockPos at = new BlockPos(number * 7, 100, number * 13);
        Map<BlockPos, String> parts = new HashMap<>();
        layout.cells().forEach(cell -> parts.put(at.offset(cell.at()), cell.part()));
        layout.heavy().forEach(heavy -> parts.put(at.offset(heavy), "heavy"));
        Set<BlockPos> crawl = new HashSet<>();
        if (layout.crawl() != null) {
            layout.crawl().path().forEach(cell -> crawl.add(at.offset(cell)));
            parts.put(at.offset(layout.crawl().cache()), RelicShape.LOCKER);
        }
        return new Wreck(parts, crawl, LockedRoom.cut(parts, crawl, RandomSource.create(seed + LockedRoom.SEED)));
    }

    private static List<Wreck> arksWithARoom() {
        List<Wreck> arks = new ArrayList<>();
        for (int number = 0; number < SEEDS; number++) {
            Wreck ark = wreck("ark", 48, 62, number);
            if (ark.room() != null) {
                arks.add(ark);
            }
        }
        assertFalse(arks.isEmpty());
        return arks;
    }

    /** What the note says of each design given a room: how many of 300 wrecks have a place for one. A count that moves is a changed cutter. */
    @Test
    void howOftenEachDesignHasAPlace() {
        Map<String, Integer> rooms = new LinkedHashMap<>();
        for (int number = 0; number < SEEDS; number++) {
            rooms.merge("transport", wreck("transport", 24, 38, number).room() == null ? 0 : 1, Integer::sum);
            rooms.merge("ark", wreck("ark", 48, 62, number).room() == null ? 0 : 1, Integer::sum);
            rooms.merge("great_ark", wreck("great_ark", 100, 130, number).room() == null ? 0 : 1, Integer::sum);
        }
        assertEquals(Map.of("transport", 46, "ark", 190, "great_ark", 268), rooms);
    }

    /** The parts with the room in them, as the world holds them: the door, the cache and a wall are blocks, an open cell is none. */
    private static Set<BlockPos> solid(Wreck wreck) {
        Set<BlockPos> solid = new HashSet<>(wreck.parts().keySet());
        wreck.room().open().forEach(solid::remove);
        solid.addAll(wreck.room().walls());
        solid.add(wreck.room().door());
        solid.add(wreck.room().door().above());
        solid.add(wreck.room().cache());
        return solid;
    }

    private static Set<BlockPos> reached(BlockPos from, Set<BlockPos> solid, int most) {
        Set<BlockPos> seen = new HashSet<>(Set.of(from));
        List<BlockPos> next = new ArrayList<>(seen);
        while (!next.isEmpty() && seen.size() <= most) {
            BlockPos at = next.remove(next.size() - 1);
            for (Direction way : Direction.values()) {
                BlockPos beside = at.relative(way);
                if (!solid.contains(beside) && seen.add(beside)) {
                    next.add(beside);
                }
            }
        }
        return seen;
    }

    @Test
    void theRoomIsClosedAllRoundButForItsDoor() {
        for (Wreck ark : arksWithARoom()) {
            LockedRoom.Cut room = ark.room();
            Set<BlockPos> solid = solid(ark);
            BlockPos inside = room.door().relative(room.out().getOpposite());
            assertTrue(room.open().contains(inside) && room.open().contains(inside.above()), "the doorway leads into the room");
            assertEquals(new HashSet<>(room.open()), reached(inside, solid, 100), "with its door shut the room is its own cells and no more");
        }
    }

    @Test
    void theDoorStandsOnADeckInsideTheHullAndTheCacheIsNotStraightInFromIt() {
        for (Wreck ark : arksWithARoom()) {
            LockedRoom.Cut room = ark.room();
            BlockPos front = room.door().relative(room.out());
            assertFalse(ark.parts().containsKey(front) || ark.parts().containsKey(front.above()), "a body stands before the door");
            assertTrue(ark.parts().containsKey(front.below()), "on a deck");
            Direction in = room.out().getOpposite();
            for (int deep = 1; deep <= 3; deep++) {
                assertFalse(room.cache().equals(room.door().relative(in, deep)), "the cache is in the way");
            }
        }
    }

    @Test
    void theWholeRoomLiesInOneChunk() {
        for (Wreck ark : arksWithARoom()) {
            Set<Long> chunks = new HashSet<>();
            LockedRoom.Cut room = ark.room();
            List<BlockPos> all = new ArrayList<>(room.open());
            all.addAll(room.walls());
            all.addAll(List.of(room.door(), room.cache()));
            all.forEach(at -> chunks.add(((long) (at.getX() >> 4) << 32) ^ (at.getZ() >> 4)));
            assertEquals(1, chunks.size(), "the room at " + room.door() + " lies in more than one chunk");
        }
    }

    /** Lockers, seats, the core, heavy parts and lights stay, and a crawlspace keeps its cells and doesn't lead into the room. */
    @Test
    void itTakesOnlyHullAndTrimAndLeavesTheCrawlspace() {
        int withACrawlspace = 0;
        for (Wreck ark : arksWithARoom()) {
            LockedRoom.Cut room = ark.room();
            List<BlockPos> inside = new ArrayList<>(room.open());
            inside.add(room.cache());
            List<BlockPos> taken = new ArrayList<>(inside);
            taken.addAll(List.of(room.door(), room.door().above()));
            taken.addAll(room.walls());
            for (BlockPos at : taken) {
                String part = ark.parts().get(at);
                assertTrue(part == null || part.equals(RelicShape.HULL) || part.equals(RelicShape.TRIM), "it took a " + part);
                assertFalse(ark.crawl().contains(at), "it took a cell of the crawlspace");
            }
            withACrawlspace += ark.crawl().isEmpty() ? 0 : 1;
            for (BlockPos at : inside) {
                for (Direction way : Direction.values()) {
                    assertFalse(ark.crawl().contains(at.relative(way)), "the crawlspace leads into the room");
                }
            }
        }
        assertTrue(withACrawlspace > 50, "only " + withACrawlspace + " of the arks have a crawlspace too");
    }

    /** Whatever a small body could get to round the room before, it still can, one place from another, near by. */
    @Test
    void theRoomClosesNothingOff() {
        for (Wreck ark : arksWithARoom()) {
            LockedRoom.Cut room = ark.room();
            Set<BlockPos> after = solid(ark);
            Set<BlockPos> inside = new HashSet<>(room.open());
            Set<BlockPos> box = new HashSet<>();
            BlockPos.betweenClosed(room.door().offset(-9, -9, -9), room.door().offset(9, 9, 9)).forEach(at -> box.add(at.immutable()));
            Set<BlockPos> before = new HashSet<>(ark.parts().keySet());
            Set<BlockPos> todo = new HashSet<>(box);
            todo.removeAll(before);
            while (!todo.isEmpty()) {
                BlockPos from = todo.iterator().next();
                Set<BlockPos> group = within(from, before, box);
                todo.removeAll(group);
                List<BlockPos> left = group.stream().filter(at -> !after.contains(at) && !inside.contains(at)).toList();
                if (!left.isEmpty()) {
                    assertTrue(within(left.get(0), after, box).containsAll(left), "the room at " + room.door() + " parts what was one space");
                }
            }
        }
    }

    /** With its door open a body two blocks tall gets from the room out of the wreck, and so in to it: a door on a sealed pocket is no use. */
    @Test
    void theDoorLeadsOutOfTheWreck() {
        for (Wreck ark : arksWithARoom()) {
            LockedRoom.Cut room = ark.room();
            Set<BlockPos> solid = solid(ark);
            solid.remove(room.door());
            solid.remove(room.door().above());
            // Where the feet can't be: in a block, or right under one.
            Set<BlockPos> taken = new HashSet<>(solid);
            solid.forEach(at -> taken.add(at.below()));
            var hull = net.minecraft.world.level.levelgen.structure.BoundingBox.encapsulatingPositions(solid).orElseThrow();
            Set<BlockPos> seen = new HashSet<>(Set.of(room.door()));
            ArrayDeque<BlockPos> next = new ArrayDeque<>(seen);
            boolean out = false;
            while (!out && !next.isEmpty()) {
                BlockPos at = next.poll();
                out = !hull.isInside(at);
                for (Direction way : Direction.values()) {
                    BlockPos beside = at.relative(way);
                    if (!taken.contains(beside) && seen.add(beside)) {
                        next.add(beside);
                    }
                }
            }
            assertTrue(out, "the door at " + room.door() + " leads nowhere");
        }
    }

    private static Set<BlockPos> within(BlockPos from, Set<BlockPos> solid, Set<BlockPos> box) {
        Set<BlockPos> seen = new HashSet<>(Set.of(from));
        List<BlockPos> next = new ArrayList<>(seen);
        while (!next.isEmpty()) {
            BlockPos at = next.remove(next.size() - 1);
            for (Direction way : Direction.values()) {
                BlockPos beside = at.relative(way);
                if (box.contains(beside) && !solid.contains(beside) && seen.add(beside)) {
                    next.add(beside);
                }
            }
        }
        return seen;
    }

    /** Every chunk cuts the room for itself, from its own copy of the wreck: the same one, whatever order the blocks come in. */
    @Test
    void theSameWreckAlwaysHasTheSameRoom() {
        for (Wreck ark : arksWithARoom().subList(0, 20)) {
            List<BlockPos> order = new ArrayList<>(ark.parts().keySet());
            order.sort((a, b) -> Long.compare(b.asLong(), a.asLong()));
            Map<BlockPos, String> other = new LinkedHashMap<>();
            order.forEach(at -> other.put(at, ark.parts().get(at)));
            assertEquals(LockedRoom.cut(ark.parts(), ark.crawl(), RandomSource.create(5)), LockedRoom.cut(other, ark.crawl(), RandomSource.create(5)));
        }
    }

    private static Map<BlockPos, String> hall(int width, int height, int length) {
        Map<BlockPos, String> parts = new HashMap<>();
        for (BlockPos at : BlockPos.betweenClosed(1, 0, 1, width, height, length)) {
            if (at.getX() == 1 || at.getX() == width || at.getY() == 0 || at.getY() == height || at.getZ() == 1 || at.getZ() == length) {
                parts.put(at.immutable(), RelicShape.HULL);
            }
        }
        return parts;
    }

    /** The hall with a doorway in one wall. */
    private static Map<BlockPos, String> opened(Map<BlockPos, String> hall) {
        hall.remove(new BlockPos(1, 1, 2));
        hall.remove(new BlockPos(1, 2, 2));
        return hall;
    }

    @Test
    void aWreckWithNoSpaceGetsNone() {
        assertNull(LockedRoom.cut(Map.of(), Set.of(), RandomSource.create(1)));
        assertNull(LockedRoom.cut(hall(12, 5, 12), Set.of(), RandomSource.create(1)), "a sealed hall has none: nobody gets to its door");
        assertNotNull(LockedRoom.cut(opened(hall(12, 5, 12)), Set.of(), RandomSource.create(1)), "a hall with a way in has a place");
        assertNull(LockedRoom.cut(opened(hall(12, 2, 12)), Set.of(), RandomSource.create(1)), "a crawl one block high has none");
        assertNull(LockedRoom.cut(opened(hall(4, 5, 4)), Set.of(), RandomSource.create(1)), "a hall of two by two has none");
        // The same hall full of what must stay.
        Map<BlockPos, String> full = opened(hall(12, 5, 12));
        BlockPos.betweenClosed(2, 1, 2, 11, 4, 11).forEach(at -> {
            if ((at.getX() + at.getZ()) % 2 == 1) {
                full.put(at.immutable(), RelicShape.LOCKER);
            }
        });
        assertNull(LockedRoom.cut(full, Set.of(), RandomSource.create(1)), "a hall full of lockers has none");
    }
}
