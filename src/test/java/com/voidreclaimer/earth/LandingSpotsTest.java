package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Where a ship is set down when its own landing spot before a portal is taken ({@link LandingSpots}). */
class LandingSpotsTest {
    /** A hull 5 by 5 and one high, and the room it asks for. */
    private static final AABB HULL = new AABB(-2, 66, -7, 3, 67, -2);
    private static final AABB ROOM = LandingSpots.room(HULL, HULL, 66, true);

    /** Beside a ship of its own size it goes to the right first, then the left, then out: 7 blocks each, two of them free between the hulls. */
    @Test
    void besideAShipOfItsSizeItGoesRightThenLeftThenOut() {
        for (Direction arriving : Direction.Plane.HORIZONTAL) {
            Direction right = arriving.getClockWise();
            List<AABB> taken = new ArrayList<>(List.of(HULL));
            for (BlockPos want : List.of(BlockPos.ZERO.relative(right, 7), BlockPos.ZERO.relative(right, -7), BlockPos.ZERO.relative(arriving, 7))) {
                assertEquals(want, LandingSpots.next(ROOM, arriving, taken, pos -> false), "arriving " + arriving + ", taken " + taken);
                taken.add(HULL.move(want));
            }
        }
    }

    /** Against every spot tried one by one: what it gives is clear of all boxes and blocks, and no clear spot is nearer; none given, none is clear. */
    @Test
    void itFindsTheNearestClearSpot() {
        int found = 0, none = 0;
        for (long seed = 0; seed < 200; seed++) {
            RandomSource random = RandomSource.create(seed);
            Direction arriving = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            Direction right = arriving.getClockWise();
            List<AABB> taken = new ArrayList<>(List.of(HULL));
            for (int i = random.nextInt(120); i > 0; i--) {
                double x = random.nextInt(90) - 45 + random.nextDouble(), z = random.nextInt(90) - 45 + random.nextDouble();
                taken.add(new AABB(x, 60, z, x + 1 + random.nextInt(24), 70, z + 1 + random.nextInt(24)));
            }
            List<AABB> blocks = new ArrayList<>();
            for (int i = random.nextInt(60); i > 0; i--) {
                blocks.add(new AABB(new BlockPos(random.nextInt(90) - 45, 64 + random.nextInt(6), random.nextInt(90) - 45)));
            }
            int nearest = Integer.MAX_VALUE;
            for (int out = 0; out <= LandingSpots.RANGE; out++) {
                for (int aside = -LandingSpots.RANGE; aside <= LandingSpots.RANGE; aside++) {
                    if (clear(ROOM.move(BlockPos.ZERO.relative(right, aside).relative(arriving, out)), taken, blocks)) {
                        nearest = Math.min(nearest, aside * aside + out * out);
                    }
                }
            }
            BlockPos move = LandingSpots.next(ROOM, arriving, taken, pos -> blocks.contains(new AABB(pos)));
            if (nearest == Integer.MAX_VALUE) {
                assertNull(move, "seed " + seed);
                none++;
            } else {
                assertTrue(move != null && clear(ROOM.move(move), taken, blocks), "seed " + seed + ": " + move + " is not clear");
                assertEquals(nearest, move.getX() * move.getX() + move.getZ() * move.getZ(), "seed " + seed + ": " + move);
                assertTrue(move.getX() * arriving.getStepX() + move.getZ() * arriving.getStepZ() >= 0, "seed " + seed + ": " + move + " is nearer the gate, arriving " + arriving);
                found++;
            }
        }
        assertTrue(found > 50 && none > 5, found + " found and " + none + " with none: this shows little");
    }

    private static boolean clear(AABB room, List<AABB> taken, List<AABB> blocks) {
        return taken.stream().noneMatch(room::intersects) && blocks.stream().noneMatch(room::intersects);
    }

    /** A spot just within the range is taken, one just past it is not, and what is asked for once covers every spot. */
    @Test
    void itLooksNoFurtherThanItsRange() {
        AABB area = LandingSpots.area(ROOM, Direction.SOUTH);
        assertEquals(new AABB(ROOM.minX - 32, 66, ROOM.minZ, ROOM.maxX + 32, ROOM.maxY, ROOM.maxZ + 32), area);
        // All taken but the strip furthest out.
        AABB upTo = new AABB(-100, 60, -100, 100, 80, ROOM.minZ + 32);
        assertEquals(new BlockPos(0, 0, 32), LandingSpots.next(ROOM, Direction.SOUTH, List.of(upTo), pos -> false));
        assertNull(LandingSpots.next(ROOM, Direction.SOUTH, List.of(upTo.expandTowards(0, 0, 0.5)), pos -> false));
    }

    /** Ground that blocks every spot only in the last corner read, for a hull as big as a gate lets through: it gives up in bounded time. */
    @Test
    void itGivesUpAfterReadingSoManyBlocks() {
        AABB big = LandingSpots.room(new AABB(-16, 66, 0, 16, 98, 60), new AABB(-16, 66, 0, 16, 98, 60), 66, true);
        int[] reads = new int[1];
        assertNull(LandingSpots.next(big, Direction.SOUTH, List.of(), pos -> {
            reads[0]++;
            return pos.getY() == 99 && pos.getZ() % 4 == 0 && pos.getX() % 4 == 0;
        }));
        assertTrue(reads[0] > 0 && reads[0] <= LandingSpots.MOST_READS, reads[0] + " blocks read");
        // One block in the way, the last read of the first spot, rules out unread every spot that would hold it: the second spot read is the one.
        reads[0] = 0;
        BlockPos pillar = new BlockPos(4, 68, 6);
        assertEquals(new BlockPos(0, 0, 16), LandingSpots.next(ROOM, Direction.SOUTH, List.of(HULL, new AABB(-40, 66, -9, -4, 69, 60), new AABB(9, 66, -9, 60, 69, 60)), pos -> {
            reads[0]++;
            return pos.equals(pillar);
        }));
        assertTrue(reads[0] <= 2 * 9 * 9 * 3, reads[0] + " blocks read for two spots");
    }

    /** With every spot in the way of a ship that flies on, one it does not lie in yet is taken all the same; with none, none is. */
    @Test
    void aSpotInAnothersWayIsBetterThanNone() {
        List<AABB> lie = List.of(HULL), onTheirWay = List.of(HULL.inflate(100));
        assertNull(LandingSpots.next(ROOM, Direction.SOUTH, onTheirWay, pos -> false));
        assertEquals(LandingSpots.next(ROOM, Direction.SOUTH, lie, pos -> false), LandingSpots.next(ROOM, Direction.SOUTH, onTheirWay, lie, pos -> false));
        assertEquals(new BlockPos(0, 0, 7), LandingSpots.next(ROOM, Direction.SOUTH, List.of(HULL, HULL.move(-7, 0, 0), HULL.move(7, 0, 0)), lie, pos -> false), "a spot clear of both first");
        assertNull(LandingSpots.next(ROOM, Direction.SOUTH, onTheirWay, onTheirWay, pos -> false));
    }

    /** Another ship's box reaches as far as it comes in three seconds, by one set down at a speed of its own: only level, and 32 blocks at most. */
    @Test
    void theWayAnotherShipTakesIsNoClearSpot() {
        assertEquals(HULL, LandingSpots.along(HULL, Vec3.ZERO, Vec3.ZERO));
        assertEquals(HULL, LandingSpots.along(HULL, new Vec3(0, -9, 4), new Vec3(0, 1, 4)), "both fly on alike, one falls");
        assertEquals(HULL.expandTowards(0, 0, 15), LandingSpots.along(HULL, new Vec3(0, 0, 8), new Vec3(0, 0, 3)), "it catches up with one ahead");
        assertEquals(HULL.expandTowards(0, 0, -9), LandingSpots.along(HULL, Vec3.ZERO, new Vec3(0, 0, 3)), "one behind flies into it");
        assertEquals(HULL.expandTowards(32, 0, 0), LandingSpots.along(HULL, new Vec3(100, 0, 0), Vec3.ZERO));
        // Sides taken: ahead of a ship at rest is clear, ahead of a fast one is not until its three seconds are over.
        List<AABB> sides = List.of(new AABB(-60, 60, -9, -4, 70, 60), new AABB(5, 60, -9, 60, 70, 60));
        for (double speed : new double[] {0, 5}) {
            List<AABB> taken = new ArrayList<>(sides.stream().map(side -> side.move(side.minX < 0 ? -1 : 1, 0, 0)).toList());
            taken.add(LandingSpots.along(HULL, new Vec3(0, 0, speed), Vec3.ZERO));
            assertEquals(new BlockPos(0, 0, 7 + (int) (3 * speed)), LandingSpots.next(ROOM, Direction.SOUTH, taken, pos -> false), "at " + speed + " blocks a second");
        }
    }

    /** A hull that comes askew keeps a block free round where it swings to, and two round where it is set down; its floor is never lower than asked. */
    @Test
    void aHullThatSwingsNeedsMoreRoom() {
        assertEquals(new AABB(-4, 66, -9, 5, 69, 0), ROOM);
        assertEquals(new AABB(-4, 66, -9, 5, 69, 0), LandingSpots.room(HULL, HULL.inflate(0.4), 66, true), "a hair askew");
        AABB swung = LandingSpots.room(HULL, new AABB(-6, 64, -8, 7, 70, -1), 65, true);
        assertEquals(new AABB(-7, 65, -9, 8, 71, 0), swung);
        assertFalse(ROOM.contains(-6.5, 66.5, -4));
        // In space no ground is under it: what a pitched hull dips into is asked for too, and never less than the crew's feet need.
        assertEquals(new AABB(-7, 63, -9, 8, 71, 0), LandingSpots.room(HULL, new AABB(-6, 64, -8, 7, 70, -1), 65, false));
        assertEquals(new AABB(-7, 62, -9, 8, 71, 0), LandingSpots.room(HULL, new AABB(-6, 64, -8, 7, 70, -1), 62, false));
    }
}
