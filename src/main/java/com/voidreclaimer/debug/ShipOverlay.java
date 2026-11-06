package com.voidreclaimer.debug;

import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.ThrusterLike;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Ships as photo mode's overlay shows them, read from Sable on the server: each ship's box, centre of mass and velocity, and an arrow
 * per thruster: its available force in grey, what it pushes with now in orange. Those are what decide how a ship behaves, and none
 * can be judged from a picture.
 */
public final class ShipOverlay {
    public static final int BOX = 0xFF50E070;
    public static final int MASS = 0xFFFF40FF;
    public static final int VELOCITY = 0xFF40C0FF;
    public static final int FORCE_NOW = 0xFFFF9020;
    public static final int FORCE_MAX = 0xFF808080;
    /** The sweep of fast ships: the box that met where it set out, where it met, what it met, and where and which way. */
    public static final int SWEEP_FROM = 0xFF8A7A30;
    public static final int SWEEP_MET = 0xFFFFE040;
    public static final int SWEEP_OBSTACLE = 0xFFFF5050;
    public static final int SWEEP_POINT = 0xFFFFFFFF;
    /** The longest thruster arrow, in blocks; the strongest thruster on the ship draws this long. */
    private static final double ARROW = 3.0;

    private ShipOverlay() {}

    /** Adds every ship within {@code range} blocks of {@code around}. */
    public static void add(ServerLevel level, Vec3 around, double range, DebugShapes shapes, List<String> facts) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return;
        }
        for (SubLevel subLevel : container.getAllSubLevels()) {
            if (subLevel instanceof ServerSubLevel ship && !ship.isRemoved()
                    && toVec(ship.logicalPose().position()).distanceTo(around) <= range) {
                add(level, ship, shapes, facts);
            }
        }
    }

    private static Vec3 toVec(org.joml.Vector3dc v) {
        return new Vec3(v.x(), v.y(), v.z());
    }

    private static void add(ServerLevel level, ServerSubLevel ship, DebugShapes shapes, List<String> facts) {
        int[] min = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
        int[] max = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        int blocks = 0;
        // Not Ships.blocksOf: despite its name that lists only a ship's block entities.
        for (BlockPos pos : com.voidreclaimer.station.StationAssembly.blocksOf(level, ship)) {
            blocks++;
            min[0] = Math.min(min[0], pos.getX());
            min[1] = Math.min(min[1], pos.getY());
            min[2] = Math.min(min[2], pos.getZ());
            max[0] = Math.max(max[0], pos.getX() + 1);
            max[1] = Math.max(max[1], pos.getY() + 1);
            max[2] = Math.max(max[2], pos.getZ() + 1);
        }
        if (blocks == 0) {
            return;
        }
        List<Vec3> corners = new ArrayList<>();
        for (int corner = 0; corner < 8; corner++) {
            corners.add(ship.logicalPose().transformPosition(new Vec3((corner & 1) == 0 ? min[0] : max[0],
                    (corner & 2) == 0 ? min[1] : max[1], (corner & 4) == 0 ? min[2] : max[2])));
        }
        shapes.box(corners, BOX);
        String name = ship.getName() == null || ship.getName().isEmpty() ? "ship" : ship.getName();
        Vec3 velocity = toVec(ship.latestLinearVelocity);
        var mass = ship.getMassTracker();
        Vec3 centre = corners.get(7);
        double kilograms = 0.0;
        if (mass != null && !mass.isInvalid()) {
            centre = ship.logicalPose().transformPosition(toVec(mass.getCenterOfMass()));
            kilograms = mass.getMass();
            shapes.line(centre.add(-0.5, 0, 0), centre.add(0.5, 0, 0), MASS);
            shapes.line(centre.add(0, -0.5, 0), centre.add(0, 0.5, 0), MASS);
            shapes.line(centre.add(0, 0, -0.5), centre.add(0, 0, 0.5), MASS);
        }
        shapes.arrow(centre, velocity, VELOCITY);
        List<ThrusterLike> thrusters = Ships.thrustersOf(level, ship);
        double strongest = thrusters.stream().mapToDouble(ThrusterLike::maxForce).max().orElse(0.0);
        double total = 0.0;
        for (ThrusterLike thruster : thrusters) {
            total += thruster.force();
            Vec3 at = ship.logicalPose().transformPosition(Vec3.atCenterOf(thruster.getBlockPos()));
            Direction push = thruster.pushDirection();
            Vec3 local = Vec3.atCenterOf(thruster.getBlockPos()).add(push.getStepX(), push.getStepY(), push.getStepZ());
            Vec3 way = ship.logicalPose().transformPosition(local).subtract(at);
            if (strongest > 0.0) {
                shapes.arrow(at, way.scale(ARROW * thruster.maxForce() / strongest), FORCE_MAX);
                shapes.arrow(at, way.scale(ARROW * thruster.force() / strongest), FORCE_NOW);
            }
        }
        String line = String.format(Locale.ROOT, "%s: %d blocks, mass %.0f, %.1f blocks/s, %d thrusters pushing %.0f", name, blocks, kilograms,
                velocity.length(), thrusters.size(), total);
        shapes.text(centre.add(0, 1, 0), line, BOX);
        facts.add("Ship " + line + String.format(java.util.Locale.ROOT, ", at %.1f %.1f %.1f", ship.logicalPose().position().x(), ship.logicalPose().position().y(), ship.logicalPose().position().z()));
        facts.add("  " + motion(ship));
        sweepSights(ship, shapes, facts);
    }

    /**
     * The sweep's meetings of the last few seconds ({@code ship/motion/ShipSweeper}): each as the ship's box where it set out (dim) and
     * where it met (yellow), joined by a line, the box it met in red, and a white cross where they met with a red arrow the way in.
     */
    static void sweepSights(ServerSubLevel ship, DebugShapes shapes, List<String> facts) {
        long now = ship.getLevel().getGameTime();
        for (var sight : com.voidreclaimer.ship.motion.ShipSweeper.sights(ship)) {
            shapes.box(sight.from(), SWEEP_FROM);
            shapes.box(sight.met(), SWEEP_MET);
            shapes.line(middle(sight.from()), middle(sight.met()), SWEEP_MET);
            shapes.box(sight.obstacle(), SWEEP_OBSTACLE);
            Vec3 at = sight.at();
            shapes.line(at.add(-0.3, 0, 0), at.add(0.3, 0, 0), SWEEP_POINT);
            shapes.line(at.add(0, -0.3, 0), at.add(0, 0.3, 0), SWEEP_POINT);
            shapes.line(at.add(0, 0, -0.3), at.add(0, 0, 0.3), SWEEP_POINT);
            shapes.arrow(at, sight.into(), SWEEP_OBSTACLE);
            String line = "sweep: " + sight.label() + ", " + (now - sight.tick()) + " ticks ago";
            shapes.text(at.add(0, 0.6, 0), line, SWEEP_MET);
            facts.add(String.format(Locale.ROOT, "  %s, at %.2f %.2f %.2f, in along %.2f %.2f %.2f", line, at.x, at.y, at.z, sight.into().x, sight.into().y,
                    sight.into().z));
        }
    }

    private static Vec3 middle(List<Vec3> corners) {
        Vec3 sum = Vec3.ZERO;
        for (Vec3 corner : corners) {
            sum = sum.add(corner);
        }
        return sum.scale(1.0 / corners.size());
    }

    /**
     * The ship layer's view of {@code ship} ({@code ship.motion}): how far it is from the origin and the smallest step Sable's physics can
     * make there, its speed, spin and acceleration as Sable gives them, and whether Sable has put it to sleep.
     */
    static String motion(ServerSubLevel ship) {
        var sample = com.voidreclaimer.ship.motion.ShipHistory.latest(ship);
        if (sample == null) {
            return "motion: no history yet";
        }
        Vec3 at = sample.centreOfMass();
        double out = Math.max(Math.abs(at.x), Math.max(Math.abs(at.y), Math.abs(at.z)));
        Vec3 accel = com.voidreclaimer.ship.motion.ShipHistory.acceleration(ship);
        var watch = com.voidreclaimer.ship.motion.ShipPrecision.watch(ship);
        String corrected = watch == null ? "" : String.format(Locale.ROOT, "; corrected %d times (last %.6f), restarted %d", watch.corrections, watch.lastGap, watch.restarts);
        var keep = com.voidreclaimer.ship.motion.ShipKeeper.keep(ship);
        if (ship.getLevel() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            long limited = com.voidreclaimer.ship.motion.ShipSpeedLimit.limited(ship);
            corrected += String.format(Locale.ROOT, "; speed limit %.1f (Sable: %d steps a tick)%s", com.voidreclaimer.ship.motion.ShipSpeedLimit.limit(serverLevel),
                    com.voidreclaimer.ship.motion.ShipLayer.stepsPerTick(serverLevel), limited > 0 ? ", held to it " + limited + " steps" : "");
            var sweeps = com.voidreclaimer.ship.motion.ShipSweeper.sweeps(ship);
            if (sweeps != null && sweeps.fastSteps > 0) {
                corrected += String.format(Locale.ROOT, "; swept %d fast steps: met something ahead %d times, stopped going deeper into something %d times (last %d µs%s)",
                        sweeps.fastSteps, sweeps.swept, sweeps.stopped, sweeps.lastMicros,
                        Double.isNaN(sweeps.lastTime) ? "" : String.format(Locale.ROOT, ", met something %.2f through a step", sweeps.lastTime));
            }
        }
        if (keep != null) {
            corrected += "; keeper: " + keep.facts(ship.getLevel().getGameTime()) + (keep.kept > 0 ? ", kept moving " + keep.kept + " times" : "");
        }
        double dust = com.voidreclaimer.ship.motion.ShipDustDrag.density(ship);
        if (dust > 0.0) {
            corrected += String.format(Locale.ROOT, "; in a dust cloud, density %.2f: keeps %.4f of its speed a tick", dust,
                    com.voidreclaimer.ship.motion.ShipDustDrag.keep(com.voidreclaimer.Config.CLOUD_DRAG.get() * com.voidreclaimer.Config.SHIP_CLOUD_DRAG.get(), dust, 0.05));
        }
        return String.format(Locale.ROOT, "motion: %.0f blocks out, rounding step %.6f; %.3f blocks/s, spin %.3f rad/s, accel %.3f blocks/s²%s%s", out,
                com.voidreclaimer.ship.motion.ShipKinematics.roundingStep(at), sample.linear().length(), sample.angular().length(), accel.length(),
                sample.still() ? ", asleep" : "", corrected);
    }
}
