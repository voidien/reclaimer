package com.voidreclaimer.link;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * How far an Uplink Seat's list, its orders and its recoveries reach: {@link #USE_DISTANCE} blocks from the seat's middle to the
 * nearest point of the player's box, not to its feet. A Titan's or a Shuttle's tall body clicks a seat at its eyes, many blocks above
 * its feet, so a reach taken from the feet shut the picker at once and refused a pick, an order or a recovery without a word
 * (the owner's idea n1119s-big-body-seat-reach). A body of the usual size loses nothing: its feet are in its box, so the nearest point is never further.
 * The picker ({@code ShellPickerScreen}) and the three payloads ask the same question, so they cannot disagree.
 */
public final class SeatReach {
    /** How far from a seat's middle the player's box may be for a pick, an order or a recovery from its list. */
    public static final double USE_DISTANCE = 8.0;

    private SeatReach() {
    }

    /** Squared distance from {@code point} to the nearest point of {@code box}; 0 when the point is inside it. */
    public static double distanceSqr(AABB box, Vec3 point) {
        double dx = Math.max(Math.max(box.minX - point.x, point.x - box.maxX), 0.0);
        double dy = Math.max(Math.max(box.minY - point.y, point.y - box.maxY), 0.0);
        double dz = Math.max(Math.max(box.minZ - point.z, point.z - box.maxZ), 0.0);
        return dx * dx + dy * dy + dz * dz;
    }

    /** Whether the nearest point of {@code box} is within {@code reach} blocks of {@code seatCenter}. */
    public static boolean inReach(AABB box, Vec3 seatCenter, double reach) {
        return distanceSqr(box, seatCenter) <= reach * reach;
    }

    /**
     * Whether {@code player}'s box, which follows its body's scale, is within {@link #USE_DISTANCE} blocks of the seat at {@code seat}.
     * A seat aboard a ship is at a place in the ship's plot, far from where the ship is, so its middle is taken out of the ship into the
     * world first, as Sable does for {@code Entity.distanceToSqr}, which this replaces: without it the first ship verify failed
     * {@code aSeatAboardAShipHoldsItAndWakesYouByIt} ("the seat made no link").
     */
    public static boolean inReach(Entity player, BlockPos seat) {
        Vec3 centre = dev.ryanhcode.sable.Sable.HELPER.projectOutOfSubLevel(player.level(), seat.getCenter());
        return inReach(player.getBoundingBox(), centre, USE_DISTANCE);
    }
}
