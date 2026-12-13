package com.voidreclaimer.debug;

import com.voidreclaimer.api.blackhole.VesselStanding;
import com.voidreclaimer.blackhole.BlackHoleOrbits;
import com.voidreclaimer.blackhole.BlackHolePull;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.ship.motion.ShipResume;
import com.voidreclaimer.space.OrbitMath;
import com.voidreclaimer.space.OrbitRules;
import com.voidreclaimer.station.AnchorHold;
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
 * and the speed it would come back with after an unload ({@code ship/motion/ShipResume}). Then, from where it is run, the real black
 * hole nearest (black holes Phase 5, found or not, as its pull is): every loaded vessel in its reach with its band, its closest and
 * farthest pass, its lap, the verdict of {@link OrbitRules} (in orbit, dipping into the inner band, or not bound), the margin of its
 * closest pass outside the inner band, whether its far pass leaves the pull's reach, whether its Station Anchor or a parked Helm holds it, the server's
 * standing for it ({@code blackhole/BlackHoleOrbits}) and the speed it would come back with. Read only.
 */
public final class OrbitReadout {
    private OrbitReadout() {}

    /** The test black hole's lines, then the real black hole nearest {@code from}'s. */
    public static List<String> lines(ServerLevel level, Vec3 from) {
        List<String> lines = lines(level);
        lines.addAll(real(level, from));
        lines.add(String.format(Locale.ROOT, "Remembered speeds in this level: %d rows, %d of them pinned (never evicted for room)",
                ShipResume.remembered(level), ShipResume.pinnedRows(level)));
        lines.add(wakesAway(level));
        return lines;
    }

    /**
     * {@code debug orbit watches} (n1129i-debug-orbit-watches): a line counting the orbit watches of {@code level}, then one a watch, nearest
     * its black hole first, up to {@code most} ({@link #watchLine}). Every watch, not only those near where it is run. Read only.
     */
    public static List<String> watches(ServerLevel level, int most) {
        List<BlackHoleOrbits.WatchRow> rows = BlackHoleOrbits.watches(level);
        long now = level.getServer().getTickCount();
        List<String> lines = new ArrayList<>();
        lines.add(rows.isEmpty()
                ? String.format(Locale.ROOT, "No orbit watches in this level%s; %d vessels seen loaded at the last tick",
                        com.voidreclaimer.Config.BLACK_HOLES.get() ? " (no loaded vessel in a black hole's reach)" : ": black holes are off in the config",
                        BlackHoleOrbits.seenLoaded(level))
                : String.format(Locale.ROOT, "Orbit watches in this level: %d, a look every %d ticks; %d vessels seen loaded at the last tick",
                        rows.size(), BlackHoleOrbits.lookEvery(), BlackHoleOrbits.seenLoaded(level)));
        for (int i = 0; i < rows.size(); i++) {
            if (i == most) {
                lines.add("and " + (rows.size() - most) + " more");
                break;
            }
            lines.add(watchLine(rows.get(i), now));
        }
        return lines;
    }

    /**
     * One watch's line at server tick {@code now}: the vessel, its standing ("not counted yet" before its first judged look), the run toward
     * a change, the black hole it is watched round and how far from its centre, how long ago its last look was and whether that look
     * judged nothing, what it was last told and when, and whether an edge took it since.
     */
    public static String watchLine(BlackHoleOrbits.WatchRow row, long now) {
        String standing = !row.counted() ? "not counted yet" : switch (row.state()) {
            case ORBIT -> "counted in orbit";
            case HELD -> "counted held";
            case NONE -> "counted in neither";
        };
        String look = row.unread() ? ", its body unread (the next look takes it as just arrived)"
                : row.skipped() ? ", which judged nothing (it had just arrived)" : "";
        String told = row.told() == null ? "told nothing yet"
                : String.format(Locale.ROOT, "last told it %s %d ticks ago", row.told(), now - row.toldAt());
        return String.format(Locale.ROOT, "%s: %s, %s; watched round %s at %.0f %.0f, %.1f blocks from its centre; looked at %d ticks ago%s; %s%s",
                row.name() == null ? row.ship().toString().substring(0, 8) : row.name(), standing, row.progress(), row.hole(), row.centre().x,
                row.centre().z, row.distance(), now - row.seenAt(), look, told, row.crossed() ? "; taken by an edge since that look" : "");
    }

    /**
     * How many ships woke away from their rows since the level was loaded, so kept Sable's 90% ({@code ShipResume}), and the last few,
     * each with how far it woke from where its speeds were taken.
     */
    public static String wakesAway(ServerLevel level) {
        int count = ShipResume.wakesAway(level);
        if (count == 0) {
            return "Wakes away from their rows since this level loaded: none";
        }
        List<String> last = new ArrayList<>();
        for (var miss : ShipResume.lastWakesAway(level)) {
            var ship = SubLevelContainer.getContainer(level).getSubLevel(miss.ship());
            String name = ship != null && ship.getName() != null ? ship.getName() : miss.ship().toString().substring(0, 8);
            last.add(String.format(Locale.ROOT, "%s %.2f blocks off", name, miss.distance()));
        }
        return String.format(Locale.ROOT, "Wakes away from their rows since this level loaded: %d, each keeping Sable's 90%%; the last: %s", count, String.join(", ", last));
    }

    /** The real black hole nearest {@code from} and every loaded vessel in its reach, nearest first. */
    public static List<String> real(ServerLevel level, Vec3 from) {
        List<String> lines = new ArrayList<>();
        BlackHoles.Hole hole = BlackHolePull.nearest(level, from.x, from.z);
        if (hole == null) {
            lines.add("No real black hole near here");
            return lines;
        }
        Vec3 c = hole.centre();
        double edge = hole.edge();
        record Seen(ServerSubLevel ship, Vec3 at, double distance) {}
        List<Seen> seen = new ArrayList<>();
        for (var sub : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            if (sub instanceof ServerSubLevel ship && !ship.isRemoved()) {
                Vector3d at = ship.logicalPose().position();
                Vec3 there = new Vec3(at.x, at.y, at.z);
                double distance = c.distanceTo(there);
                if (distance <= hole.reach()) {
                    seen.add(new Seen(ship, there, distance));
                }
            }
        }
        seen.sort(Comparator.comparingDouble(Seen::distance));
        // The region is the black hole's key, as debug blackhole says it, so two Matter Extractors on one hole show it (n1130a-debug-hole-key).
        lines.add(String.format(Locale.ROOT, "Black hole %s at %.0f %.0f %.0f (region %d %d), %.0f blocks from here: edge %.1f, inner band %.0f, working band %.0f, reach %.0f; %d loaded vessels in its reach",
                hole.kindId(), c.x, c.y, c.z, hole.spot().regionX(), hole.spot().regionZ(), c.distanceTo(from), edge, hole.innerBand(), hole.workingBand(), hole.reach(), seen.size()));
        for (Seen one : seen) {
            lines.add(vessel(level, hole, one.ship(), one.at(), one.distance()));
        }
        return lines;
    }

    /**
     * What the orbit catch-up would do to each loaded vessel in the reach of the real black hole nearest {@code from} were it away
     * {@code seconds} from now (black holes Phase 5, the catch-up's path and tides, read only): how its path ends
     * ({@link com.voidreclaimer.space.OrbitPath#walk}: on, lost at the edge, left the reach, or stopped at the level's height), when,
     * where and how far from where it is, its seconds in the inner band, and the tears the band would owe and the blocks it would tear
     * ({@link com.voidreclaimer.blackhole.TideReplay}, counted, nothing broken). Nothing is moved or broken.
     */
    public static List<String> catchUp(ServerLevel level, Vec3 from, double seconds) {
        List<String> lines = new ArrayList<>();
        BlackHoles.Hole hole = BlackHolePull.nearest(level, from.x, from.z);
        if (hole == null) {
            lines.add("No real black hole near here");
            return lines;
        }
        com.voidreclaimer.space.OrbitPath.Hole view = new com.voidreclaimer.space.OrbitPath.Hole(hole.centre(), hole.strength(), hole.edge(),
                hole.innerBand(), hole.reach());
        com.voidreclaimer.space.OrbitPath.Limits limits = new com.voidreclaimer.space.OrbitPath.Limits(level.getMinBuildHeight(),
                level.getMaxBuildHeight(), List.of());
        double tears = com.voidreclaimer.Config.BLACK_HOLE_TEARS.get();
        double hardness = com.voidreclaimer.Config.BLACK_HOLE_TEAR_HARDNESS.get();
        lines.add(String.format(Locale.ROOT, "Away %.0f s, round %s at %.0f %.0f %.0f (edge %.1f, inner band %.0f, reach %.0f):", seconds, hole.kindId(),
                hole.centre().x, hole.centre().y, hole.centre().z, hole.edge(), hole.innerBand(), hole.reach()));
        for (var sub : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            if (!(sub instanceof ServerSubLevel ship) || ship.isRemoved()) {
                continue;
            }
            Vector3d p = ship.logicalPose().position();
            Vec3 middle = new Vec3(p.x, p.y, p.z);
            if (middle.distanceTo(hole.centre()) > hole.reach()) {
                continue;
            }
            Vector3d v = RigidBodyHandle.of(ship).getLinearVelocity(new Vector3d());
            com.voidreclaimer.space.OrbitMath.Flight start = new com.voidreclaimer.space.OrbitMath.Flight(middle, new Vec3(v.x, v.y, v.z));
            List<com.voidreclaimer.blackhole.TideReplay.Block> blocks = new ArrayList<>();
            double inset = 0;
            for (net.minecraft.core.BlockPos pos : com.voidreclaimer.station.StationAssembly.blocksOf(level, ship)) {
                Vec3 offset = ship.logicalPose().transformPosition(Vec3.atCenterOf(pos)).subtract(middle);
                inset = Math.max(inset, offset.length());
                blocks.add(new com.voidreclaimer.blackhole.TideReplay.Block(offset,
                        com.voidreclaimer.blackhole.TideMath.cost(level.getBlockState(pos).getDestroySpeed(level, pos), hardness)));
            }
            com.voidreclaimer.space.OrbitPath.Path path = com.voidreclaimer.space.OrbitPath.walk(view, start, seconds, limits, inset);
            var replay = new com.voidreclaimer.blackhole.TideReplay.Cursor(view,
                    t -> com.voidreclaimer.space.OrbitMath.advance(view.gm(), view.centre(), start.at(), start.velocity(), t).at(), path.bandWindows(),
                    blocks, tears);
            int torn = replay.run(100_000, i -> true);
            double inBand = path.bandWindows().stream().mapToDouble(com.voidreclaimer.space.OrbitPath.Window::seconds).sum();
            Vec3 end = path.end().at();
            lines.add(String.format(Locale.ROOT, "%s: %s after %.1f s at %.0f %.0f %.0f, %.0f blocks from where it is; %.1f s in the inner band, %.1f tears owed, %d of %d blocks torn",
                    ship.getName() == null ? "a vessel" : ship.getName(), path.fate(), path.endsAt(), end.x, end.y, end.z, end.distanceTo(middle), inBand,
                    replay.owedAdded(), torn, blocks.size()));
        }
        return lines;
    }

    private static String vessel(ServerLevel level, BlackHoles.Hole hole, ServerSubLevel ship, Vec3 at, double distance) {
        Vector3d v = RigidBodyHandle.of(ship).getLinearVelocity(new Vector3d());
        Vec3 velocity = new Vec3(v.x, v.y, v.z);
        double edge = hole.edge();
        OrbitMath.Elements orbit = OrbitMath.elements(hole.strength(), hole.centre(), at, velocity);
        OrbitRules.Verdict verdict = OrbitRules.judge(orbit, hole.innerBand(), hole.reach());
        OrbitRules.Band band = OrbitRules.band(distance, edge, hole.innerBand(), hole.workingBand(), hole.reach());
        String passes = verdict.bound()
                ? String.format(Locale.ROOT, "closest pass %.1f (%.2f r), farthest %.1f (%.2f r), a lap of %.1f s", orbit.periapsis(), orbit.periapsis() / edge,
                        orbit.apoapsis(), orbit.apoapsis() / edge, orbit.period())
                : String.format(Locale.ROOT, "closest pass %.1f (%.2f r), not bound: it leaves", orbit.periapsis(), orbit.periapsis() / edge);
        String standing = verdict.orbits() ? "in orbit" : !verdict.bound() ? "not in orbit: not bound" : "not in orbit: dips into the inner band";
        String remembered = com.voidreclaimer.ship.motion.ShipSpeeds.comesBackWith(ShipResume.remembered(level, ship.getUniqueId()), level.getGameTime());
        // The server's standing ({@code BlackHoleOrbits}, once a second with a few seconds' patience), beside this look's verdict.
        String counted = VesselStanding.of(level, ship.getUniqueId())
                .map(s -> switch (s.standing()) {
                    case ORBIT -> "counted in orbit";
                    case HELD -> "counted held";
                    case NONE -> "counted in neither";
                })
                .orElse("not counted yet");
        // The watch under that standing: the run toward a change, the black hole it is watched round, and a look that judged nothing.
        String watch = com.voidreclaimer.blackhole.BlackHoleOrbits.watch(level, ship.getUniqueId())
                .map(w -> String.format(Locale.ROOT, ", %s, watched round %s at %.0f %.0f%s", w.progress(), w.hole(), w.centre().x, w.centre().z,
                        w.lastSkipped() ? ", its last look judged nothing (just arrived, or its body unread)" : ""))
                .orElse(", not watched");
        return String.format(Locale.ROOT, "%s: %.1f blocks out (%.2f r, %s band), %.2f b/s; %s; %s, margin %.1f%s%s%s; %s%s; comes back with %s, %s",
                ship.getName() == null ? "a vessel" : ship.getName(), distance, distance / edge, band.name().toLowerCase(Locale.ROOT), orbit.speed(), passes,
                standing, verdict.periapsisMargin(), verdict.leavesReach() && verdict.bound() ? ", its far pass leaves the reach" : "",
                AnchorHold.holdsNow(level, ship) ? ", held by its Station Anchor" : "",
                com.voidreclaimer.ship.HelmBlockEntity.parkedAboard(level, ship) ? ", held by its parked Helm" : "", counted, watch, remembered,
                ShipResume.rowKept(level, ship.getUniqueId()));
    }

    /** The test black hole's lines. */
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
        lines.add(String.format(Locale.ROOT, "Test black hole, edge %.0f: %d loaded vessels within %.0f blocks; %d vessels have remembered speeds in this level, %d of them pinned",
                attractor.edge(), seen.size(), attractor.reach(), ShipResume.remembered(level), ShipResume.pinnedRows(level)));
        for (Seen one : seen) {
            ServerSubLevel ship = one.ship();
            double speed = RigidBodyHandle.of(ship).getLinearVelocity(new Vector3d()).length();
            double a = OrbitMath.semiMajorAxis(gm, one.distance(), speed);
            String lap = Double.isInfinite(a) ? "not bound: it leaves" : String.format(Locale.ROOT, "a lap of %.1f s, %.1f blocks out on average", OrbitMath.lapSeconds(gm, a), a);
            String remembered = com.voidreclaimer.ship.motion.ShipSpeeds.comesBackWith(ShipResume.remembered(level, ship.getUniqueId()), level.getGameTime());
            lines.add(String.format(Locale.ROOT, "%s: %.1f blocks out, %.2f b/s (a circle here %.2f), %s; comes back with %s, %s",
                    ship.getName() == null ? "a vessel" : ship.getName(), one.distance(), speed, OrbitMath.circularSpeed(gm, one.distance()), lap, remembered,
                    ShipResume.rowKept(level, ship.getUniqueId())));
        }
        return lines;
    }
}
