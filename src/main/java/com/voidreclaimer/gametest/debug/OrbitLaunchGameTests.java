package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blackhole.VesselStanding;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.debug.OrbitBurn;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.debug.OrbitScene;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.OrbitMath;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

/**
 * {@code scene orbit launch} (the owner's ask of 2026-12-10, {@code debug/OrbitBurn}): a deck at rest near the small real black hole
 * nearest spawn burns itself into orbit, capped at a Drone's thrust, and the server counts it in orbit. It runs in a batch of its own: it
 * builds round a real hole another test may fly near.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class OrbitLaunchGameTests {
    private OrbitLaunchGameTests() {}

    /**
     * Edges out the test starts: 5, nearer than the scene's 8, so two laps (about 19 s each round a small hole) fit in a GameTest's 900
     * ticks; the scene's own 8 is flown for three laps in {@code OrbitBurnTest}.
     */
    private static final double EDGES = 5;
    /** Laps the radius must hold after the burn. */
    private static final double LAPS = 2;
    /** The most seconds the burn may take from rest: the circle's speed at the cap, and a margin for the pull it fights. */
    private static final double MOST_BURN = 2.5;

    /**
     * Built at rest {@link #EDGES} edges out, the deck burns: no faster than the cap, done within {@link #MOST_BURN} seconds, at the circle's
     * speed then; the server counts it in orbit round that hole once {@code orbitEnterSeconds} of looks have passed; and its distance from
     * the hole stays within 5% of where the burn left it for {@link #LAPS} laps.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "hole_orbit_launch")
    public static void aDeckAtRestBurnsIntoAnOrbitTheServerCounts(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        Vec3 spawn = new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5);
        BlackHoles.Hole hole = OrbitScene.nearestSmall(space, spawn);
        helper.assertTrue(hole != null, "no small black hole within " + OrbitScene.HOLE_SEARCH_REGIONS + " regions of spawn");
        Vec3 c = hole.centre();
        int radius = (int) Math.round(EDGES * hole.edge());
        List<long[]> forced = force(space, BlockPos.containing(c), radius + 16);
        double drag = Config.SHIP_CLOUD_DRAG.get();
        int enter = Config.BLACK_HOLE_ORBIT_ENTER_SECONDS.get();
        ServerSubLevel[] deck = new ServerSubLevel[1];
        long[] burnedAt = {-1};
        double[] from = new double[1];
        double[] band = {Double.MAX_VALUE, 0};
        double[] fastest = {0};
        Runnable tidy = () -> {
            OrbitScene.removeAll(space, OrbitScene.LAUNCH_PREFIX);
            Config.SHIP_CLOUD_DRAG.set(drag);
            for (long[] chunk : forced) {
                space.setChunkForced((int) chunk[0], (int) chunk[1], false);
            }
        };
        double lapTicks = 2 * Math.PI * radius / OrbitMath.circularSpeed(hole.strength(), radius) * 20;
        // At the test's top level, so it runs every tick.
        helper.onEachTick(() -> {
            ServerSubLevel ship = deck[0];
            if (ship == null || ship.isRemoved()) {
                return;
            }
            Vector3d at = ship.logicalPose().position();
            double r = new Vec3(at.x - c.x, at.y - c.y, at.z - c.z).length();
            Vector3d v = RigidBodyHandle.of(ship).getLinearVelocity(new Vector3d());
            if (burnedAt[0] < 0) {
                fastest[0] = Math.max(fastest[0], v.length());
                OrbitBurn.Ended ended = OrbitBurn.ended(ship.getUniqueId());
                if (ended == null) {
                    return;
                }
                burnedAt[0] = space.getGameTime();
                from[0] = r;
                double circular = OrbitMath.circularSpeed(hole.strength(), r);
                VoidReclaimer.LOGGER.info("Orbit launch: burned {} s, {}, at {} blocks ({} R) going {} b/s of a circular {}",
                        String.format(Locale.ROOT, "%.2f", ended.seconds()), ended.reached() ? "in orbit" : "gave up", String.format(Locale.ROOT, "%.2f", r),
                        String.format(Locale.ROOT, "%.2f", r / hole.edge()), String.format(Locale.ROOT, "%.3f", v.length()), String.format(Locale.ROOT, "%.3f", circular));
                String wrong = !ended.reached() || ended.seconds() > MOST_BURN
                        ? "the burn " + (ended.reached() ? "took " + ended.seconds() + " s" : "gave up after " + ended.seconds() + " s")
                        : ended.seconds() < 0.9 * circular / OrbitBurn.CAP ? "the burn took " + ended.seconds() + " s, faster than the cap allows"
                        : Math.abs(v.length() - circular) > 0.02 * circular ? "the burn ended at " + v.length() + " b/s, not the circle's " + circular
                        : fastest[0] > 1.05 * circular ? "the burn went past the circle's speed, to " + fastest[0] + " b/s of " + circular
                        : null;
                if (wrong != null) {
                    deck[0] = null;
                    tidy.run();
                    helper.fail(wrong);
                }
                return;
            }
            band[0] = Math.min(band[0], r);
            band[1] = Math.max(band[1], r);
            long since = space.getGameTime() - burnedAt[0];
            if (since == (enter + 2) * 20L) {
                Optional<VesselStanding> now = VesselStanding.of(space, ship.getUniqueId());
                if (now.isEmpty() || now.get().standing() != VesselStanding.Standing.ORBIT || now.get().hole() != hole.spot().key()) {
                    deck[0] = null;
                    tidy.run();
                    helper.fail("after " + (enter + 2) + " s the server does not count it in orbit round the hole: " + now);
                }
            }
            if (since >= LAPS * lapTicks) {
                deck[0] = null;
                VoidReclaimer.LOGGER.info("Orbit launch: {} laps from {} blocks, the radius {} to {}", LAPS, String.format(Locale.ROOT, "%.2f", from[0]),
                        String.format(Locale.ROOT, "%.2f", band[0]), String.format(Locale.ROOT, "%.2f", band[1]));
                tidy.run();
                helper.assertTrue(band[0] > 0.95 * from[0] && band[1] < 1.05 * from[0],
                        "the orbit did not hold for " + LAPS + " laps: " + band[0] + " to " + band[1] + " blocks round " + from[0]);
                helper.succeed();
            }
        });
        // A while for the forced chunks to load, and with them any deck an earlier run left, which building takes away.
        helper.runAfterDelay(40, () -> {
            Config.SHIP_CLOUD_DRAG.set(0.0);
            OrbitScene.buildLaunch(space, hole, EDGES);
            deck[0] = named(space, OrbitScene.LAUNCH_PREFIX + radius);
            if (deck[0] == null || !OrbitBurn.burning(deck[0].getUniqueId())) {
                tidy.run();
                helper.fail("the scene built no deck " + OrbitScene.LAUNCH_PREFIX + radius + " with a burn armed");
                return;
            }
            Vector3d v = RigidBodyHandle.of(deck[0]) == null ? new Vector3d() : RigidBodyHandle.of(deck[0]).getLinearVelocity(new Vector3d());
            if (v.length() > 0.01) {
                tidy.run();
                helper.fail("the deck did not start at rest: " + v.length() + " b/s");
            }
        });
    }

    /**
     * {@code debug burn <ship>} (the owner's Build it, n1210u-idea-debug-burn): a vessel {@link #EDGES} edges out going clockwise at 60% of
     * the circle's speed, armed by the command, burns to the circle's speed still going clockwise, the command's source is told it is in
     * orbit, and its distance holds within 5% for a lap.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "hole_orbit_debug_burn")
    public static void debugBurnTakesAClockwiseVesselIntoItsOwnOrbit(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        Vec3 spawn = new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5);
        BlackHoles.Hole hole = OrbitScene.nearestSmall(space, spawn);
        helper.assertTrue(hole != null, "no small black hole within " + OrbitScene.HOLE_SEARCH_REGIONS + " regions of spawn");
        Vec3 c = hole.centre();
        int radius = (int) Math.round(EDGES * hole.edge());
        String name = OrbitScene.LAUNCH_PREFIX + radius;
        List<long[]> forced = force(space, BlockPos.containing(c), radius + 16);
        List<Component> heard = new ArrayList<>();
        ServerSubLevel[] deck = new ServerSubLevel[1];
        long[] burnedAt = {-1};
        double[] from = new double[1];
        double[] band = {Double.MAX_VALUE, 0};
        int[] waited = {0};
        Runnable tidy = () -> {
            OrbitScene.removeAll(space, OrbitScene.LAUNCH_PREFIX);
            for (long[] chunk : forced) {
                space.setChunkForced((int) chunk[0], (int) chunk[1], false);
            }
        };
        double lapTicks = 2 * Math.PI * radius / OrbitMath.circularSpeed(hole.strength(), radius) * 20;
        helper.runAfterDelay(40, () -> {
            OrbitScene.buildLaunch(space, hole, EDGES);
            deck[0] = named(space, name);
            if (deck[0] == null) {
                tidy.run();
                helper.fail("the scene built no deck " + name);
                return;
            }
            // Not the scene's own burn: the command's, on a vessel already going round the other way.
            OrbitBurn.forget(deck[0].getUniqueId());
            double circular = OrbitMath.circularSpeed(hole.strength(), radius);
            RigidBodyHandle.of(deck[0]).addLinearAndAngularVelocity(new Vector3d(0, 0, -0.6 * circular), new Vector3d());
            helper.runAfterDelay(2, () -> {
                var source = space.getServer().createCommandSourceStack().withPermission(Commands.LEVEL_GAMEMASTERS).withLevel(space)
                        .withPosition(c.add(0, hole.reach() + 5, 0)).withRotation(Vec2.ZERO).withSource(TestCommands.hearing(heard::add));
                space.getServer().getCommands().performPrefixedCommand(source, "void_reclaimer debug burn " + name);
                if (!OrbitBurn.burning(deck[0].getUniqueId())) {
                    tidy.run();
                    helper.fail("debug burn armed no burn on " + name + ": " + said(heard));
                }
            });
        });
        helper.onEachTick(() -> {
            ServerSubLevel ship = deck[0];
            if (ship == null || ship.isRemoved() || OrbitBurn.burning(ship.getUniqueId())) {
                return;
            }
            OrbitBurn.Ended ended = OrbitBurn.ended(ship.getUniqueId());
            if (ended == null) {
                return;
            }
            Vector3d at = ship.logicalPose().position();
            Vec3 out = new Vec3(at.x - c.x, at.y - c.y, at.z - c.z);
            double r = out.length();
            if (burnedAt[0] < 0) {
                // The end line goes out at the server tick's end, after this test's tick: wait for it, a few ticks at most.
                if (!said(heard).contains(name + ": ") && waited[0]++ < 5) {
                    return;
                }
                Vector3d v = RigidBodyHandle.of(ship).getLinearVelocity(new Vector3d());
                Vec3 velocity = new Vec3(v.x, v.y, v.z);
                double circular = OrbitMath.circularSpeed(hole.strength(), r);
                double anticlockwise = velocity.dot(new Vec3(-out.z, 0, out.x).normalize());
                VoidReclaimer.LOGGER.info("Debug burn test: {} after {} s at {} blocks, {} b/s of a circular {} ({} anticlockwise); said {}",
                        ended.reached() ? "in orbit" : "gave up", String.format(Locale.ROOT, "%.2f", ended.seconds()), String.format(Locale.ROOT, "%.2f", r),
                        String.format(Locale.ROOT, "%.3f", velocity.length()), String.format(Locale.ROOT, "%.3f", circular),
                        String.format(Locale.ROOT, "%.3f", anticlockwise), said(heard));
                burnedAt[0] = space.getGameTime();
                from[0] = r;
                String wrong = !ended.reached() ? "the burn gave up after " + ended.seconds() + " s"
                        : Math.abs(velocity.length() - circular) > 0.02 * circular ? "the burn ended at " + velocity.length() + " b/s, not the circle's " + circular
                        : anticlockwise > -0.98 * circular ? "it does not go clockwise at the circle's speed: " + anticlockwise + " b/s anticlockwise"
                        : !said(heard).contains(name + ": in orbit") ? "the command's source was not told it is in orbit: " + said(heard)
                        : null;
                if (wrong != null) {
                    deck[0] = null;
                    tidy.run();
                    helper.fail(wrong);
                }
                return;
            }
            band[0] = Math.min(band[0], r);
            band[1] = Math.max(band[1], r);
            if (space.getGameTime() - burnedAt[0] >= lapTicks) {
                deck[0] = null;
                tidy.run();
                helper.assertTrue(band[0] > 0.95 * from[0] && band[1] < 1.05 * from[0],
                        "the orbit did not hold for a lap: " + band[0] + " to " + band[1] + " blocks round " + from[0]);
                helper.succeed();
            }
        });
    }

    /**
     * An old launch deck that joins the level after the scene was built again (Sable brings a ship back later than its chunks: the
     * owner's tumbling deck on the T14, 2026-12-11) is taken away within a few ticks ({@code debug/StaleSceneDecks}), and the deck just
     * built stays. The old deck is stood in by a one-block ship given the scene's name after the build, on the far side of the hole. The
     * launch is built over {@code scene orbit hole}'s decks first, which it takes away: its deck at rest lay on the middle hole deck's
     * circle, which met it (the owner's run, the same day).
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "hole_orbit_stale_deck")
    public static void anOldLaunchDeckThatJoinsAfterARebuildIsTakenAway(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        Vec3 spawn = new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5);
        BlackHoles.Hole hole = OrbitScene.nearestSmall(space, spawn);
        helper.assertTrue(hole != null, "no small black hole within " + OrbitScene.HOLE_SEARCH_REGIONS + " regions of spawn");
        Vec3 c = hole.centre();
        int radius = (int) Math.round(EDGES * hole.edge());
        String name = OrbitScene.LAUNCH_PREFIX + radius;
        List<long[]> forced = force(space, BlockPos.containing(c), radius + 16);
        ServerSubLevel[] stray = new ServerSubLevel[1];
        Runnable tidy = () -> {
            OrbitScene.removeAtHole(space);
            for (long[] chunk : forced) {
                space.setChunkForced((int) chunk[0], (int) chunk[1], false);
            }
        };
        helper.runAfterDelay(40, () -> {
            OrbitScene.buildAtHole(space, hole, null, null);
            OrbitScene.buildLaunch(space, hole, EDGES);
            ServerSubLevel deck = named(space, name);
            if (deck == null) {
                tidy.run();
                helper.fail("the scene built no deck " + name);
                return;
            }
            long holeDecks = SubLevelContainer.getContainer(space).getAllSubLevels().stream()
                    .filter(s -> !s.isRemoved() && s.getName() != null && s.getName().startsWith(OrbitScene.HOLE_PREFIX)).count();
            if (holeDecks > 0) {
                OrbitScene.removeAtHole(space);
                tidy.run();
                helper.fail("the launch left " + holeDecks + " of scene orbit hole's decks going round");
                return;
            }
            BlockPos at = BlockPos.containing(c.add(-radius, 0, 0));
            space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, space, 8, null);
            stray[0] = SubLevelAssemblyHelper.assembleBlocks(space, at, gathered.blocks(), gathered.boundingBox());
            if (stray[0] == null) {
                tidy.run();
                helper.fail("no stand-in old deck was made");
                return;
            }
            stray[0].setName(name);
            helper.runAfterDelay(5, () -> {
                boolean strayGone = stray[0].isRemoved();
                boolean deckKept = !deck.isRemoved() && deck == named(space, name);
                if (!strayGone) {
                    SubLevelContainer.getContainer(space).removeSubLevel(stray[0], SubLevelRemovalReason.REMOVED);
                }
                tidy.run();
                helper.assertTrue(strayGone, "the old deck that joined after the build was not taken away");
                helper.assertTrue(deckKept, "the deck just built did not stay");
                helper.succeed();
            });
        });
    }

    private static String said(List<Component> heard) {
        StringBuilder all = new StringBuilder();
        heard.forEach(line -> all.append(line.getString()).append(" | "));
        return all.toString();
    }

    /** Forces every chunk within {@code r} blocks of {@code centre} each way. */
    private static List<long[]> force(ServerLevel space, BlockPos centre, int r) {
        List<long[]> forced = new ArrayList<>();
        for (int cx = (centre.getX() - r) >> 4; cx <= (centre.getX() + r) >> 4; cx++) {
            for (int cz = (centre.getZ() - r) >> 4; cz <= (centre.getZ() + r) >> 4; cz++) {
                space.setChunkForced(cx, cz, true);
                forced.add(new long[] {cx, cz});
            }
        }
        return forced;
    }

    private static ServerSubLevel named(ServerLevel space, String name) {
        for (var sub : SubLevelContainer.getContainer(space).getAllSubLevels()) {
            if (sub instanceof ServerSubLevel ship && !ship.isRemoved() && name.equals(ship.getName())) {
                return ship;
            }
        }
        return null;
    }
}
