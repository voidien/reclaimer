package com.voidreclaimer.station;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import javax.annotation.Nullable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A Repair Bay's room when the bay is built aboard a ship (bay-on-ship): its box lies in the carrier's plot, so a vessel is inside when its
 * hull box, turned into the carrier's plot, lies in the box, and Sable is asked for the vessels round the box turned into the world. Pure:
 * the poses come in as functions, so it is tested without a level. A bay on no ship passes the identity and reads as before.
 */
public final class BayRoom {
    private BayRoom() {}

    /** The eight corners of {@code box}. */
    public static List<Vec3> corners(AABB box) {
        List<Vec3> out = new ArrayList<>(8);
        for (double x : new double[] {box.minX, box.maxX}) {
            for (double y : new double[] {box.minY, box.maxY}) {
                for (double z : new double[] {box.minZ, box.maxZ}) {
                    out.add(new Vec3(x, y, z));
                }
            }
        }
        return out;
    }

    /** The least box round {@code points}, each taken through {@code turn} first. */
    public static AABB bounds(List<Vec3> points, UnaryOperator<Vec3> turn) {
        double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY, minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;
        for (Vec3 point : points) {
            Vec3 at = turn.apply(point);
            minX = Math.min(minX, at.x);
            minY = Math.min(minY, at.y);
            minZ = Math.min(minZ, at.z);
            maxX = Math.max(maxX, at.x);
            maxY = Math.max(maxY, at.y);
            maxZ = Math.max(maxZ, at.z);
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    /** Where to ask Sable for vessels: the room's box, in the carrier's plot, turned into the world by {@code carrierToWorld}. */
    public static AABB worldBounds(AABB room, UnaryOperator<Vec3> carrierToWorld) {
        return bounds(corners(room), carrierToWorld);
    }

    /**
     * Whether a vessel lies wholly inside {@code room} (in the carrier's plot): every corner of its hull box in its own plot,
     * {@code hull}, taken by {@code vesselToCarrier} into the carrier's plot, lies in the room, within {@link BayHoldRules#inside}'s slack.
     */
    public static boolean inside(AABB room, AABB hull, UnaryOperator<Vec3> vesselToCarrier) {
        return BayHoldRules.inside(room, bounds(corners(hull), vesselToCarrier));
    }

    /** From the world into the room's frame: the carrier's plot through its pose undone, or the world itself for a bay on no ship. */
    public static UnaryOperator<Vec3> toRoom(@Nullable ServerSubLevel carrier) {
        return carrier == null ? UnaryOperator.identity() : at -> carrier.logicalPose().transformPositionInverse(at);
    }

    /** From the room's frame into the world: the carrier's pose, or the world itself for a bay on no ship. */
    public static UnaryOperator<Vec3> toWorld(@Nullable ServerSubLevel carrier) {
        return carrier == null ? UnaryOperator.identity() : at -> carrier.logicalPose().transformPosition(at);
    }

    /**
     * {@code ship}'s hull box in the room's frame: for a bay on no ship its box in the world ({@code ShipCatchUp.box}), as before; aboard a
     * carrier, the corners of its plot's box taken through its pose into the world and back through the carrier's into the carrier's plot.
     */
    public static AABB hull(ServerSubLevel ship, @Nullable ServerSubLevel carrier) {
        var plot = ship.getPlot() == null ? null : ship.getPlot().getBoundingBox();
        if (carrier == null || plot == null) {
            AABB world = com.voidreclaimer.ship.motion.ShipCatchUp.box(ship);
            return carrier == null ? world : bounds(corners(world), toRoom(carrier));
        }
        AABB own = new AABB(plot.minX(), plot.minY(), plot.minZ(), plot.maxX() + 1, plot.maxY() + 1, plot.maxZ() + 1);
        UnaryOperator<Vec3> room = toRoom(carrier);
        return bounds(corners(own), at -> room.apply(ship.logicalPose().transformPosition(at)));
    }
}
