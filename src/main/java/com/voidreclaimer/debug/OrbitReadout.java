package com.voidreclaimer.debug;

import com.voidreclaimer.ship.motion.ShipResume;
import com.voidreclaimer.space.OrbitMath;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * {@code debug orbit}: every loaded vessel within the level's test black hole's reach ({@link DebugAttractor}), nearest first, with
 * how far out it is, how fast it goes, the lap its speed gives there (vis-viva, so an ellipse's too) against a circle's speed there,
 * and the speed it would come back with after an unload ({@code ship/motion/ShipResume}).
 */
public final class OrbitReadout {
    private OrbitReadout() {}

    public static List<String> lines(ServerLevel level) {
        DebugAttractor.Attractor attractor = DebugAttractor.of(level);
        List<String> lines = new ArrayList<>();
        if (attractor == null) {
            lines.add("No test black hole here; set one with debug attractor here <edge>, or build the orbit scene");
            return lines;
        }
        double gm = attractor.strength();
        Vec3 c = attractor.centre();
        record Seen(ServerSubLevel ship, double distance) {}
        List<Seen> seen = new ArrayList<>();
        for (var sub : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            if (sub instanceof ServerSubLevel ship && !ship.isRemoved()) {
                Vector3d at = ship.logicalPose().position();
                double distance = c.distanceTo(new Vec3(at.x, at.y, at.z));
                if (distance <= attractor.reach()) {
                    seen.add(new Seen(ship, distance));
                }
            }
        }
        seen.sort(Comparator.comparingDouble(Seen::distance));
        lines.add(String.format(Locale.ROOT, "Test black hole, edge %.0f: %d loaded vessels within %.0f blocks; %d vessels have remembered speeds in this level",
                attractor.edge(), seen.size(), attractor.reach(), ShipResume.remembered(level)));
        for (Seen one : seen) {
            ServerSubLevel ship = one.ship();
            double speed = RigidBodyHandle.of(ship).getLinearVelocity(new Vector3d()).length();
            double a = OrbitMath.semiMajorAxis(gm, one.distance(), speed);
            String lap = Double.isInfinite(a) ? "not bound: it leaves" : String.format(Locale.ROOT, "a lap of %.1f s, %.1f blocks out on average", OrbitMath.lapSeconds(gm, a), a);
            String remembered = ShipResume.remembered(level, ship.getUniqueId())
                    .map(s -> String.format(Locale.ROOT, "%.2f b/s", Math.sqrt(s.vx() * s.vx() + s.vy() * s.vy() + s.vz() * s.vz())))
                    .orElse("none");
            lines.add(String.format(Locale.ROOT, "%s: %.1f blocks out, %.2f b/s (a circle here %.2f), %s; comes back with %s",
                    ship.getName() == null ? "a vessel" : ship.getName(), one.distance(), speed, OrbitMath.circularSpeed(gm, one.distance()), lap, remembered));
        }
        return lines;
    }
}
