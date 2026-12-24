package com.voidreclaimer.earth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * Where a ship comes out of an Atmospheric Portal when something lies in its own landing spot: the nearest clear spot to a side of it or
 * further out from the gate, never nearer the gate (land-beside, the owner's yes to n1223f-idea-land-beside). Pure: everything is a box, and
 * the world's blocks are asked through a predicate.
 */
final class LandingSpots {
    /** How far (blocks) to each side of the landing spot, and how far out from it, another is looked for. */
    static final int RANGE = 32;
    /** Blocks kept free round a hull set down there, on its sides and over it: as far off it as its crew may hover ({@link ShipPortalTravel#HELD_NEAR}). */
    static final int MARGIN = 2;
    /** Blocks read before the search gives up: a big hull before a rugged slope would read millions. */
    static final int MOST_READS = 250_000;
    /** Seconds of the way another ship makes, as seen from the one set down, that are kept free too ({@link #along}). */
    static final double AHEAD_SECONDS = 3.0;
    /** Every spot but the landing spot itself, as blocks to the right of the way the ship arrives and blocks out, nearest first; of two as near, the one less far out, then the right one. */
    private static final List<int[]> NEAREST_FIRST = nearestFirst();

    private LandingSpots() {}

    private static List<int[]> nearestFirst() {
        List<int[]> spots = new ArrayList<>();
        for (int out = 0; out <= RANGE; out++) {
            for (int right = RANGE; right >= -RANGE; right--) {
                if (out != 0 || right != 0) {
                    spots.add(new int[] {right, out});
                }
            }
        }
        spots.sort(Comparator.comparingInt(spot -> spot[0] * spot[0] + spot[1] * spot[1]));
        return List.copyOf(spots);
    }

    /**
     * The box that has to be free for a hull set down in {@code hull}: {@link #MARGIN} round it, and a block round {@code turned}, the box it
     * swings into once it is given its exact way. Its floor is {@code floor}, the lowest row the hull or its crew's feet need: before a gate
     * that stands {@code onGround} the ground is just under that, and out in space a pitched hull needs what it dips into free too.
     */
    static AABB room(AABB hull, AABB turned, double floor, boolean onGround) {
        AABB round = hull.inflate(MARGIN).minmax(turned.inflate(1.0));
        return new AABB(round.minX, onGround ? floor : Math.min(floor, turned.minY - 1.0), round.minZ, round.maxX, round.maxY, round.maxZ);
    }

    /**
     * {@code box}, a ship's, with where it comes in the next {@link #AHEAD_SECONDS} at {@code speed} (blocks a second, level) by one that is set down
     * at {@code own}: ahead of a ship that still flies out from the gate is no clear spot for a slower one, nor behind one for a faster. At most
     * {@link #RANGE} blocks of it.
     */
    static AABB along(AABB box, net.minecraft.world.phys.Vec3 speed, net.minecraft.world.phys.Vec3 own) {
        net.minecraft.world.phys.Vec3 way = speed.subtract(own).multiply(AHEAD_SECONDS, 0, AHEAD_SECONDS);
        double length = way.length();
        return box.expandTowards(length > RANGE ? way.scale(RANGE / length) : way);
    }

    /** Everything a search for {@code room} can touch, for asking once what lies there. */
    static AABB area(AABB room, Direction arriving) {
        Direction right = arriving.getClockWise();
        return room.expandTowards(at(right, arriving, RANGE, RANGE)).expandTowards(at(right, arriving, -RANGE, 0));
    }

    private static net.minecraft.world.phys.Vec3 at(Direction right, Direction arriving, int toTheRight, int out) {
        return net.minecraft.world.phys.Vec3.atLowerCornerOf(BlockPos.ZERO.relative(right, toTheRight).relative(arriving, out));
    }

    /**
     * {@link #next} clear of {@code onTheirWay}, the boxes of what lies there with where it comes next; with none, clear of {@code lie}, where it
     * is now: rather a spot another ship may drift into, as Sable pushes the two apart, than none.
     */
    @Nullable
    static BlockPos next(AABB room, Direction arriving, List<AABB> onTheirWay, List<AABB> lie, Predicate<BlockPos> blocked) {
        BlockPos clear = next(room, arriving, onTheirWay, blocked);
        return clear != null || onTheirWay.equals(lie) ? clear : next(room, arriving, lie, blocked);
    }

    /**
     * How far to move {@code room} to the nearest spot that touches none of {@code taken} and holds no {@code blocked} block, or null when
     * there is none within {@link #RANGE} or {@link #MOST_READS} blocks were read. A block found in the way rules out every spot that would
     * hold it, unread. {@code blocked} is handed a position it must not keep.
     */
    @Nullable
    static BlockPos next(AABB room, Direction arriving, List<AABB> taken, Predicate<BlockPos> blocked) {
        List<AABB> ruledOut = new ArrayList<>(taken);
        Direction right = arriving.getClockWise();
        int reads = 0;
        for (int[] spot : NEAREST_FIRST) {
            BlockPos move = BlockPos.ZERO.relative(right, spot[0]).relative(arriving, spot[1]);
            AABB there = room.move(move);
            if (ruledOut.stream().anyMatch(there::intersects)) {
                continue;
            }
            BlockPos inTheWay = null;
            for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(there.minX), Mth.floor(there.minY), Mth.floor(there.minZ),
                    Mth.ceil(there.maxX) - 1, Mth.ceil(there.maxY) - 1, Mth.ceil(there.maxZ) - 1)) {
                if (reads++ >= MOST_READS) {
                    return null;
                }
                if (blocked.test(pos)) {
                    inTheWay = pos.immutable();
                    break;
                }
            }
            if (inTheWay == null) {
                return move;
            }
            ruledOut.add(new AABB(inTheWay));
        }
        return null;
    }
}
