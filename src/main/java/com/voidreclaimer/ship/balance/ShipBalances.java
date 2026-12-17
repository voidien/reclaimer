package com.voidreclaimer.ship.balance;

import com.voidreclaimer.ship.Aboard;
import com.voidreclaimer.ship.PropulsionThrusters;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.ThrusterLike;
import dev.propulsionteam.propulsionsimulated.content.thruster.AbstractThrusterBlockEntity;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Reads a ship's {@link ShipBalance} on the server, through Sable's public API as the ship layer does ({@code ShipHistory.centreOfMass}):
 * the mass tracker's mass and centre, the ship's logical pose for the world's centre, and the thrusters a Helm flies with
 * ({@link Ships#partsOf}): ours ({@link ThrusterLike}) and Create Propulsion's ({@link PropulsionThrusters#balanceRead}). Also picks the
 * ship a player's balance view shows ({@link #shipFor}). Server thread only.
 */
public final class ShipBalances {
    private ShipBalances() {}

    /**
     * {@code ship}'s centre of mass in the world now (the mass tracker's centre through the ship's logical pose, as {@link #read} gives it),
     * or null while Sable has no mass worked out for it. Cheap: it walks no blocks, so the Vessel Sensor reads it for every vessel it lists.
     */
    @Nullable
    public static Vec3 centreWorld(ServerSubLevel ship) {
        var tracker = ship.getMassTracker();
        if (tracker == null || tracker.isInvalid()) {
            return null;
        }
        var centre = tracker.getCenterOfMass();
        return ship.logicalPose().transformPosition(new Vec3(centre.x(), centre.y(), centre.z()));
    }

    /** {@code ship}'s balance now, or null while Sable has no mass worked out for it. */
    @Nullable
    public static ShipBalance read(ServerLevel level, ServerSubLevel ship) {
        var tracker = ship.getMassTracker();
        if (tracker == null || tracker.isInvalid()) {
            return null;
        }
        var centre = tracker.getCenterOfMass();
        Vec3 local = new Vec3(centre.x(), centre.y(), centre.z());
        Vec3 world = ship.logicalPose().transformPosition(local);
        Ships.Parts parts = Ships.partsOf(level, ship);
        List<ShipBalance.Read> thrusters = new ArrayList<>(parts.thrusters().size() + parts.propulsion().size());
        for (ThrusterLike thruster : parts.thrusters()) {
            Direction push = thruster.pushDirection();
            thrusters.add(ShipBalance.Read.ofBlock(thruster.getBlockPos(), new Vec3(push.getStepX(), push.getStepY(), push.getStepZ()), thruster.force(),
                    thruster.maxForce()));
        }
        for (AbstractThrusterBlockEntity thruster : parts.propulsion()) {
            thrusters.add(PropulsionThrusters.balanceRead(thruster));
        }
        return ShipBalance.of(ship.getUniqueId(), tracker.getMass(), local, world, thrusters);
    }

    /**
     * The ship whose balance {@code player}'s view shows: the one they are aboard ({@link Aboard#shipOf}: held in its frame, seated at its
     * Helm, or on it by Sable's count), or else the one whose block they look at within their reach ({@code blockInteractionRange}); null
     * for neither.
     */
    @Nullable
    public static ServerSubLevel shipFor(ServerPlayer player) {
        if (Aboard.shipOf(player) instanceof ServerSubLevel aboard && !aboard.isRemoved()) {
            return aboard;
        }
        // Aboard or not, Sable hands a look at a ship's block back in the ship's own blocks, so its plot names the ship.
        HitResult hit = player.pick(player.blockInteractionRange(), 1f, false);
        if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK) {
            return Ships.shipAt(player.serverLevel(), block.getBlockPos());
        }
        return null;
    }
}
