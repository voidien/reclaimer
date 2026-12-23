package com.voidreclaimer.debug;

import com.voidreclaimer.flight.GForceMeter;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.jump.JoinedHulls;
import com.voidreclaimer.ship.jump.Jumps;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * Moves a vessel far in one step, the way the jump drive will (the Jump Drive page, rows {@code n1119l-jump-*}), to try a jump before
 * the drive exists: in its own level, turned and moving as it was ({@code n1119l-jump-motion}: a jump keeps the speed it had). Sable's
 * in-level teleport keeps the vessel's id, blocks and contents, and the bodies held in its frame or seated on it come along (the spikes of
 * 2026-11-19); what stands loose on its deck stays behind until the jump itself carries it. The far end is loaded first and held a
 * little, as the drive's spool holds it ({@link Jumps#holdFarEnd}): a vessel set down in chunks that are not loaded is put away by Sable
 * at once, and its Helm's seat with it, which left the pilot behind where the vessel had been (a client session, 2026-11-20).
 */
public final class ShipJump {
    private ShipJump() {}

    /** What a jump did: where the vessel's middle was and went, and its speed in blocks a second before and just after. */
    public record Result(Vec3 from, Vec3 to, Vec3 speedBefore, Vec3 speedAfter) {
        /** How far the vessel went, in blocks. */
        public double distance() {
            return from.distanceTo(to);
        }
    }

    /**
     * Why {@code debug shipjump} leaves {@code ship} where it is: a joint of it, or of a hull joined to it, ends on the world or on a hull
     * not loaded, and would be stretched over the whole way ({@link JoinedHulls#tiedAt}). Names the joint and where it is. Null when free.
     */
    @Nullable
    public static String tied(ServerLevel level, ServerSubLevel ship) {
        BlockPos at = JoinedHulls.of(level, ship).tiedAt();
        if (at == null) {
            return null;
        }
        ServerSubLevel hull = Ships.shipAt(level, at);
        Vec3 world = Ships.worldCentre(level, at);
        return String.format(Locale.ROOT, "the %s at %.1f %.1f %.1f, aboard %s, ends on a block of the world or on a hull not loaded",
                level.getBlockState(at).getBlock().getName().getString(), world.x, world.y, world.z,
                hull == null ? "no vessel" : ShipSpeed.vessel(hull.getName(), hull.getUniqueId()));
    }

    /** Puts {@code ship}'s middle (its pose's place) at {@code to}, turned and moving as it was. */
    public static Result jump(ServerSubLevel ship, Vec3 to) {
        RigidBodyHandle handle = RigidBodyHandle.of(ship);
        var pose = ship.logicalPose();
        Vector3dc at = pose.position();
        Vec3 from = new Vec3(at.x(), at.y(), at.z());
        Vec3 before = speed(handle);
        if (ship.getLevel() instanceof ServerLevel level) {
            JoinedHulls chain = JoinedHulls.of(level, ship);
            Jumps.holdFarEnd(level, to, Jumps.farChunks(chain));
            BlockPos chunk = BlockPos.containing(to);
            level.getChunk(chunk.getX() >> 4, chunk.getZ() >> 4);
            for (var hull : chain.hulls()) {
                var box = hull.boundingBox();
                GForceMeter.carried(level, new AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()));
            }
            chain.move(level, to.subtract(from));
        } else {
            handle.teleport(new Vector3d(to.x, to.y, to.z), new Quaterniond(pose.orientation()));
        }
        return new Result(from, to, before, speed(handle));
    }

    /**
     * {@code debug shiplevel}: puts {@code ship} back as it was built, unturned, where it is, and stops it: the camera check's held cases
     * leave the scene ship turned by their spins, and a 61-block body never stood on a deck left 137° over (camera-harness, 2026-12-14).
     */
    public static void level(ServerSubLevel ship) {
        ShipSpeed.spin(ship, Vec3.ZERO);
        ShipSpeed.set(ship, Vec3.ZERO);
        Vector3dc at = ship.logicalPose().position();
        RigidBodyHandle.of(ship).teleport(new Vector3d(at.x(), at.y(), at.z()), new Quaterniond());
    }

    /** Moves {@code ship} by {@code by} from where it is. */
    public static Result jumpBy(ServerSubLevel ship, Vec3 by) {
        Vector3dc at = ship.logicalPose().position();
        return jump(ship, new Vec3(at.x() + by.x, at.y() + by.y, at.z() + by.z));
    }

    private static Vec3 speed(RigidBodyHandle handle) {
        Vector3d speed = handle.getLinearVelocity(new Vector3d());
        return new Vec3(speed.x, speed.y, speed.z);
    }
}
