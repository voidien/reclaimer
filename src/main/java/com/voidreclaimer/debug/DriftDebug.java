package com.voidreclaimer.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.AsteroidBody;
import com.voidreclaimer.asteroid.AsteroidField;
import com.voidreclaimer.asteroid.DriftingRocks;
import com.voidreclaimer.space.NaturalFields;
import com.voidreclaimer.space.NaturalGravity;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * {@code debug drift}: the drifting rocks in the level ({@link DriftingRocks}), and {@code debug drift lift [count]}, which lifts the
 * nearest small rocks round you that are still as the generator left them and do not pull, chosen or not, at the drift's speeds from config (to see and
 * measure them; the drift by itself lifts only the chosen ones, {@link DriftingRocks#look}).
 */
public final class DriftDebug {
    /** How far from the player {@code debug drift lift} looks for small rocks. */
    public static final double RANGE = 256.0;
    /** How many drifting rocks the list names. */
    private static final int LISTED = 8;
    /** Natural gravity off, so that {@code why} lists the rocks that pull as well. */
    private static final NaturalGravity.Rules EVERY_ROCK = new NaturalGravity.Rules(0.0, 0.0, 0.0);

    private DriftDebug() {}

    /** {@code debug drift}: how many rocks drift in this level, and the nearest few with their size, place and motion. */
    public static int list(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        Vec3 at = source.getPosition();
        List<ServerSubLevel> rocks = new ArrayList<>(DriftingRocks.drifting(level));
        rocks.sort(Comparator.comparingDouble(ship -> DriftingRocks.where(ship).distanceToSqr(at)));
        List<String> lines = new ArrayList<>();
        lines.add("Drifting rocks in " + level.dimension().location() + ": " + rocks.size());
        lines.add("  " + settings());
        for (ServerSubLevel ship : rocks.subList(0, Math.min(LISTED, rocks.size()))) {
            lines.add("  " + describe(level, ship, at));
        }
        say(source, lines);
        return rocks.size();
    }

    /**
     * {@code debug drift lift [count]}: lifts up to {@code count} of the small rocks within {@link #RANGE} blocks, nearest first, skipping
     * any that is not as the generator left it or not loaded, and says what each became.
     */
    public static int lift(CommandSourceStack source, int count) {
        ServerLevel level = source.getLevel();
        Vec3 at = source.getPosition();
        List<String> lines = new ArrayList<>();
        int lifted = 0;
        int skipped = 0;
        AsteroidField field = DriftingRocks.field(level);
        if (field == null) {
            say(source, List.of("This level's rocks are not the mod's generator's: nothing to lift"));
            return 0;
        }
        for (AsteroidBody body : DriftingRocks.smallNear(field, level, at, RANGE)) {
            if (lifted >= count) {
                break;
            }
            List<BlockPos> blocks = DriftingRocks.blocksOf(body);
            if (!DriftingRocks.untouched(level, body, blocks)) {
                skipped++;
                continue;
            }
            DriftingRocks.Settings settings = DriftingRocks.Settings.fromConfig();
            ServerSubLevel ship = DriftingRocks.lift(level, blocks, DriftingRocks.motion(level.getRandom(), settings.slowest(), settings.fastest(),
                    settings.mostTumble()));
            if (ship == null) {
                skipped++;
                continue;
            }
            lifted++;
            lines.add("  " + describe(level, ship, at));
        }
        lines.add(0, "Lifted " + lifted + " small rock" + (lifted == 1 ? "" : "s") + " within " + (int) RANGE + " blocks; skipped " + skipped
                + " mined, built on, not loaded or refused by Sable");
        say(source, lines);
        return lifted;
    }

    /** What the drift by itself goes by now: on or off, and its numbers from config. */
    private static String settings() {
        if (!Config.DRIFT.get()) {
            return "Drift by itself: off (asteroids.drift)";
        }
        DriftingRocks.Settings s = DriftingRocks.Settings.fromConfig();
        return String.format(Locale.ROOT, "Drift by itself: %s; %.0f%% of small rocks, on a player's approach within %.0f, at most %d round a player,"
                + " none within %.0f of the spawn, %.2f to %.2f b/s, up to %.2f turns a minute", DriftingRocks.paused() ? "paused (a test's switch)" : "on",
                s.share() * 100.0, s.approach(), s.mostNear(), s.clearOfSpawn(), s.slowest(), Math.max(s.slowest(), s.fastest()),
                s.mostTumble() * 60.0 / (2.0 * Math.PI));
    }

    private static String describe(ServerLevel level, ServerSubLevel ship, Vec3 from) {
        Vec3 at = DriftingRocks.where(ship);
        String motion = "no motion read";
        RigidBodyHandle handle = RigidBodyHandle.of(ship);
        if (handle != null && handle.isValid()) {
            double speed = handle.getLinearVelocity(new Vector3d()).length();
            double turns = handle.getAngularVelocity(new Vector3d()).length() * 60.0 / (2.0 * Math.PI);
            motion = String.format(Locale.ROOT, "%.2f b/s, tumbling %.2f turns a minute", speed, turns);
        }
        return String.format(Locale.ROOT, "%s, %d blocks, at %.0f %.0f %.0f (%.0f blocks off): %s", ship.getUniqueId().toString().substring(0, 8),
                blocks(level, ship), at.x, at.y, at.z, at.distanceTo(from), motion);
    }

    /** Every block of the rock: {@code Ships.blocksOf} has only block entities, which a rock has none of, so it read 0. */
    private static int blocks(ServerLevel level, ServerSubLevel ship) {
        return com.voidreclaimer.station.StationAssembly.blocksOf(level, ship).size();
    }

    /**
     * {@code debug drift why}: the nearest {@link #LISTED} small rocks within {@link #RANGE} blocks and why each may lift or may not
     * ({@link DriftingRocks#why}), changing nothing: to see what keeps a real world's rocks from lifting.
     */
    public static int why(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        Vec3 at = source.getPosition();
        com.voidreclaimer.asteroid.AsteroidField field = DriftingRocks.field(level);
        if (field == null) {
            say(source, List.of("This level's rocks are not the mod's generator's: nothing to lift"));
            return 0;
        }
        // Every small rock, those that pull too, each said why.
        List<AsteroidBody> near = DriftingRocks.smallNear(field, level.getMinBuildHeight(), level.getMaxBuildHeight(), at, RANGE, EVERY_ROCK);
        NaturalGravity.Rules rules = NaturalFields.rules();
        List<String> lines = new ArrayList<>();
        lines.add("Small rocks within " + (int) RANGE + " blocks: " + near.size() + ", " + near.stream().filter(body -> !DriftingRocks.mayDrift(body, rules)).count()
                + " of them pull and never drift");
        DriftingRocks.Settings settings = DriftingRocks.Settings.fromConfig();
        for (AsteroidBody body : near.subList(0, Math.min(LISTED, near.size()))) {
            lines.add(String.format(Locale.ROOT, "  %.0f away: ", body.center().distanceTo(at)) + DriftingRocks.why(level, body, rules)
                    + (DriftingRocks.mayDrift(body, rules) ? "; " + byItself(body, settings) : ""));
        }
        say(source, lines);
        return near.size();
    }

    /**
     * Whether the drift by itself would lift {@code body}'s rock as a player comes near ({@link DriftingRocks#look}): one of the share chosen
     * by its seed, and far enough from the spawn.
     */
    static String byItself(AsteroidBody body, DriftingRocks.Settings settings) {
        if (!DriftingRocks.chosen(body.noiseSeed(), settings.share())) {
            return String.format(Locale.ROOT, "not one of the %.0f%% that drift by themselves", settings.share() * 100.0);
        }
        if (body.center().distanceTo(settings.spawn()) < settings.clearOfSpawn()) {
            return "chosen, but too near the spawn to drift by itself";
        }
        return "chosen to drift by itself";
    }

    private static void say(CommandSourceStack source, List<String> lines) {
        for (String line : lines) {
            source.sendSuccess(() -> Component.literal(line), false);
            VoidReclaimer.LOGGER.info("[drift] {}", line);
        }
    }
}
