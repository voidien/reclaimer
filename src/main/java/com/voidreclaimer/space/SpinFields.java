package com.voidreclaimer.space;

import com.voidreclaimer.Config;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * The spin gravity of the ships in a level ({@link SpinGravity}, held bodies plan Phase 5): each ship turning faster than config
 * {@code gravity.spinThreshold} throws what is inside its bounds (its own block bounds, in its frame) outward from its axis.
 *
 * <p>Loose things it pushes: mobs, items, XP and parked shells on the server, and a body on thrusters through its own client
 * ({@code ThrusterFlight} reads {@code ZeroGravity.pullOn}). Where no field and no boots hold a body, the hold rule takes it into the spinning ship's frame with its up toward the axis
 * ({@code space.hold.Holds}, part 5.2b), so it stands on the rim.
 *
 * <p>The server reads each vessel's spin from Sable. The player's own client goes by the spins the server sent it ({@link SpinSync},
 * gravity sync PR 3), and reads a vessel's spin from the poses it has seen ({@link #fromPoses}) only until the first list for its
 * dimension comes, and in any other client level.
 */
public final class SpinFields {
    /**
     * On the player's own client, the spins the server last sent it by vessel, any vessel not in it being still; null for any other
     * level (Ponder's, a render world), until the first list for its dimension comes, and on a server. Installed by the client.
     */
    public static volatile java.util.function.Function<Level, java.util.Map<java.util.UUID, SpinSync.Spin>> clientSpins = level -> null;

    private SpinFields() {}

    /** One spinning ship's pull at a place. */
    public record Spun(java.util.UUID ship, Vec3 pull) {}

    /**
     * The pull of every spinning ship whose bounds hold {@code at}, added up to no more than normal gravity. The server reads each
     * ship's turning from Sable; the player's client goes by what the server sent ({@link SpinSync}).
     */
    public static Vec3 pull(Level level, Vec3 at) {
        return total(at(level, at));
    }

    /** Ships in the order of their ids, whatever order a side finds them in. */
    private static final java.util.Comparator<Spun> BY_SHIP = java.util.Comparator.comparing(Spun::ship);

    /**
     * Pulls added up in the order of their ships' ids, to no more than normal gravity after each: Sable lists the ships at a place in its own
     * order, which is not the same on the server and a client, and the cap after each makes the sum depend on the order (a small centrifuge
     * inside a turning ring).
     */
    static Vec3 total(java.util.List<Spun> spun) {
        java.util.List<Spun> ordered = spun;
        if (spun.size() > 1) {
            ordered = new java.util.ArrayList<>(spun);
            ordered.sort(BY_SHIP);
        }
        Vec3 total = Vec3.ZERO;
        for (Spun one : ordered) {
            total = GravityField.add(total, one.pull());
        }
        return total;
    }

    /** Each spinning ship whose bounds hold {@code at} and that pulls there, with its pull: for the hold rule, which takes one frame. */
    public static java.util.List<Spun> at(Level level, Vec3 at) {
        double threshold = Config.SPIN_GRAVITY_THRESHOLD.get();
        java.util.List<Spun> out = java.util.List.of();
        if (!(level instanceof ServerLevel)) {
            java.util.Map<java.util.UUID, SpinSync.Spin> sent = clientSpins.apply(level);
            if (sent != null && sent.isEmpty()) {
                // The server sent no ship turning fast enough to pull, and a ship it sent none for pulls nothing here (fromSent): so Sable is
                // not asked, which would test every ship this client has against every loose thing, every tick.
                return out;
            }
        }
        for (SubLevelAccess access : SableCompanion.INSTANCE.getAllIntersecting(level, new BoundingBox3d(new AABB(at, at).inflate(1.0E-3)))) {
            if (!holds(access, at)) {
                continue;
            }
            Vec3 pull = of(level, access, at, threshold);
            if (pull.lengthSqr() > 0.0) {
                if (out.isEmpty()) {
                    out = new java.util.ArrayList<>();
                }
                out.add(new Spun(access.getUniqueId(), pull));
            }
        }
        return out;
    }

    /**
     * Whether {@code at} is inside {@code access}'s own block bounds, in its frame: Sable finds a ship by the box around it that stands
     * square to the world, which a turned ship fills only in part, so a thing just past a tilted ship's corner was pulled too (2026-11-28).
     * A ship whose blocks this side can't read keeps Sable's box, as before.
     */
    private static boolean holds(SubLevelAccess access, Vec3 at) {
        if (!(access instanceof SubLevel ship) || ship.getPlot() == null) {
            return true;
        }
        BoundingBox3ic blocks = ship.getPlot().getBoundingBox();
        // An empty box (min past max) says nothing of where the blocks are.
        return blocks == null || blocks.minX() > blocks.maxX() || within(access.logicalPose().transformPositionInverse(at), blocks.minX(), blocks.minY(), blocks.minZ(),
                blocks.maxX(), blocks.maxY(), blocks.maxZ());
    }

    /** Whether {@code local} lies within the blocks from {@code (minX, minY, minZ)} to {@code (maxX, maxY, maxZ)}, both corner blocks in. */
    static boolean within(Vec3 local, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        return local.x >= minX && local.x <= maxX + 1.0 && local.y >= minY && local.y <= maxY + 1.0 && local.z >= minZ && local.z <= maxZ + 1.0;
    }

    private static Vec3 of(Level level, SubLevelAccess access, Vec3 at, double threshold) {
        if (!(level instanceof ServerLevel)) {
            java.util.Map<java.util.UUID, SpinSync.Spin> sent = clientSpins.apply(level);
            return sent == null ? fromPoses(level, access, at, threshold) : fromSent(sent.get(access.getUniqueId()), access, at, threshold);
        }
        if (!(access instanceof ServerSubLevel ship)) {
            return Vec3.ZERO;
        }
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        if (body == null || !body.isValid()) {
            return Vec3.ZERO;
        }
        Vector3d spin = body.getAngularVelocity(new Vector3d());
        var middle = ship.getMassTracker() == null ? null : ship.getMassTracker().getCenterOfMass();
        Vec3 centre = middle == null ? new Vec3(ship.logicalPose().position().x(), ship.logicalPose().position().y(), ship.logicalPose().position().z())
                : ship.logicalPose().transformPosition(new Vec3(middle.x(), middle.y(), middle.z()));
        return SpinGravity.pull(new Vec3(spin.x, spin.y, spin.z), centre, at, threshold);
    }

    /**
     * One ship's pull at {@code at} from what this side has seen of its poses ({@code body.ShipMotion}): its turning from how its
     * orientation changed, about the point its pose turns on ({@link #turnsOn}). What a client pulls a body on thrusters with, so the
     * body's own move agrees with the server's rule; near the server's value for a ship turning steadily, behind it while the spin changes.
     */
    public static Vec3 fromPoses(Level level, SubLevelAccess ship, Vec3 at, double threshold) {
        return SpinGravity.pull(com.voidreclaimer.body.ShipMotion.spin(level, ship), turnsOn(ship), at, threshold);
    }

    /**
     * One ship's pull at {@code at} from the spin the server sent ({@link SpinSync}), its centre placed by this side's pose of the ship;
     * none when the server sent none for it ({@code spin} null), as it sends none for a ship turning too slowly to pull.
     */
    public static Vec3 fromSent(@javax.annotation.Nullable SpinSync.Spin spin, SubLevelAccess ship, Vec3 at, double threshold) {
        return spin == null ? Vec3.ZERO : SpinGravity.pull(spin.spin(), ship.logicalPose().transformPosition(spin.centre()), at, threshold);
    }

    /** The point in the world {@code ship}'s pose turns on: its centre of mass, as measured ({@code SpinGravityGameTests}). */
    public static Vec3 turnsOn(SubLevelAccess ship) {
        var point = ship.logicalPose().rotationPoint();
        return ship.logicalPose().transformPosition(new Vec3(point.x(), point.y(), point.z()));
    }
}
