package com.voidreclaimer.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.SpinGravity;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * {@code debug spin}: the spin of the vessel you are in, or of the nearest one within {@link #NEAR} blocks, with the spin gravity
 * it gives where you stand ({@code space/SpinGravity}, {@code SpinFields}); {@code debug spin <rate> [x|y|z]} sets that vessel
 * turning at {@code rate} radians a second about one of its own axes (its up, y, when none is named), leaving its drift as it is.
 * A ring to try spin gravity in is then a vessel and one command.
 */
public final class SpinReadout {
    private SpinReadout() {}

    /** How far off the nearest vessel may be when you are in none. */
    public static final double NEAR = 64.0;
    /** Radians a second squared times blocks, over this, is blocks per tick squared. */
    private static final double TICKS_SQUARED = 400.0;

    /** The vessel {@code debug spin} means at {@code at}: one whose bounds hold the place, else the nearest loaded one within {@link #NEAR}. */
    @Nullable
    public static ServerSubLevel pick(ServerLevel level, Vec3 at) {
        ServerSubLevel best = null;
        double bestDistance = Double.MAX_VALUE;
        for (var access : SableCompanion.INSTANCE.getAllIntersecting(level, new BoundingBox3d(new AABB(at, at).inflate(1.0E-3)))) {
            if (access instanceof ServerSubLevel ship && !ship.isRemoved()) {
                double distance = centre(ship).distanceTo(at);
                if (distance < bestDistance) {
                    best = ship;
                    bestDistance = distance;
                }
            }
        }
        if (best != null) {
            return best;
        }
        for (var sub : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            if (sub instanceof ServerSubLevel ship && !ship.isRemoved()) {
                double distance = centre(ship).distanceTo(at);
                if (distance <= NEAR && distance < bestDistance) {
                    best = ship;
                    bestDistance = distance;
                }
            }
        }
        return best;
    }

    /** The vessel's centre of mass in the world: a point on its spin axis, as {@code SpinFields} takes it. */
    public static Vec3 centre(ServerSubLevel ship) {
        var middle = ship.getMassTracker() == null ? null : ship.getMassTracker().getCenterOfMass();
        Vector3d at = ship.logicalPose().position();
        return middle == null ? new Vec3(at.x, at.y, at.z) : ship.logicalPose().transformPosition(new Vec3(middle.x(), middle.y(), middle.z()));
    }

    /** The readout for the vessel at {@code at}; one line saying so where there is none. */
    public static List<String> lines(ServerLevel level, Vec3 at) {
        List<String> lines = new ArrayList<>();
        ServerSubLevel ship = pick(level, at);
        RigidBodyHandle body = ship == null ? null : RigidBodyHandle.of(ship);
        if (body == null || !body.isValid()) {
            lines.add(String.format(Locale.ROOT, "No vessel here or within %.0f blocks", NEAR));
            return lines;
        }
        Vector3d turning = body.getAngularVelocity(new Vector3d());
        Vec3 spin = new Vec3(turning.x, turning.y, turning.z);
        double rate = spin.length();
        double threshold = Config.SPIN_GRAVITY_THRESHOLD.get();
        double share = Config.SPIN_HOLD_SHARE.get();
        Vec3 centre = centre(ship);
        String name = ship.getName() == null ? "a vessel" : ship.getName();
        if (!(rate > 1.0E-6)) {
            lines.add(String.format(Locale.ROOT, "%s: not turning (pushes from %.2f rad/s)", name, threshold));
            return lines;
        }
        Vec3 axis = spin.scale(1.0 / rate);
        Vec3 arm = at.subtract(centre);
        double out = arm.subtract(axis.scale(arm.dot(axis))).length();
        // What the turning gives with no threshold and no cap, to say how far under either it is.
        double raw = rate * rate / TICKS_SQUARED * out;
        double pull = SpinGravity.pull(spin, centre, at, threshold).length();
        double holdsFrom = share * GravityField.NORMAL / (rate * rate / TICKS_SQUARED);
        lines.add(String.format(Locale.ROOT, "%s: turning %.3f rad/s (%.2f turns a minute) about (%.2f, %.2f, %.2f); %s", name, rate, rate * 60.0 / (2.0 * Math.PI),
                axis.x, axis.y, axis.z, rate > threshold ? "over the " + fmt(threshold) + " rad/s that pushes" : "under the " + fmt(threshold) + " rad/s that pushes: no spin gravity"));
        lines.add(String.format(Locale.ROOT, "  you are %.2f blocks from its axis: pull %.4f b/t² (%.0f%% of normal%s); it holds a body from %.0f%% of normal, %.1f blocks out",
                out, pull, 100.0 * pull / GravityField.NORMAL, pull == 0.0 && raw > 0.0 ? String.format(Locale.ROOT, ", %.0f%% but for the threshold", 100.0 * raw / GravityField.NORMAL)
                        : raw > GravityField.NORMAL ? ", capped" : "", 100.0 * share, holdsFrom));
        return lines;
    }

    private static String fmt(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    /**
     * Sets the vessel at {@code at} turning at {@code rate} radians a second about its own {@code axis} (as it lies in the world now),
     * whatever it was turning at; its drift stays. Returns the vessel, or null where there is none.
     */
    @Nullable
    public static ServerSubLevel set(ServerLevel level, Vec3 at, double rate, Direction.Axis axis) {
        ServerSubLevel ship = pick(level, at);
        RigidBodyHandle body = ship == null ? null : RigidBodyHandle.of(ship);
        if (body == null || !body.isValid()) {
            return null;
        }
        Vec3 way = ship.logicalPose().transformNormal(new Vec3(axis == Direction.Axis.X ? 1 : 0, axis == Direction.Axis.Y ? 1 : 0, axis == Direction.Axis.Z ? 1 : 0)).normalize();
        Vector3d now = body.getAngularVelocity(new Vector3d());
        body.addLinearAndAngularVelocity(new Vector3d(), new Vector3d(way.x * rate - now.x, way.y * rate - now.y, way.z * rate - now.z));
        com.voidreclaimer.ship.motion.ShipG.reset(ship);
        return ship;
    }
}
