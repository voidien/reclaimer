package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.blackhole.BuiltinBlackHoles;
import com.voidreclaimer.debug.DebugAttractor;
import com.voidreclaimer.debug.OrbitRockScene;
import com.voidreclaimer.debug.OrbitScene;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.OrbitMath;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

/**
 * {@code scene orbit hole} (the owner's ask of 2026-12-10, {@code debug/OrbitScene.buildAtHole}): three decks round the small real black
 * hole nearest spawn, 3.5, 8 and 16 of its edge radii out, each going round on its circle under that hole's own pull, with no test black
 * hole set. It runs in a batch of its own: it builds round a real hole another test may fly near.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class OrbitSceneHoleGameTests {
    private OrbitSceneHoleGameTests() {}

    /** Ticks the decks fly before they are read: a quarter of the inner deck's lap of about 11 seconds, a little of the outer's. */
    private static final int FLY_TICKS = 60;
    /** The owner's answer of 2026-12-10: the decks 3.5, 8 and 16 edge radii out. */
    private static final double[] OWNER_EDGES = {3.5, 8, 16};

    /**
     * Built twice (the second takes the first's decks away), the scene has three decks named for their radii, the radii the owner chose
     * in edges of the hole; the test black hole's scene's tidy-up leaves them be; and after {@link #FLY_TICKS} ticks each is still on its
     * circle round the real hole, at that circle's speed for the hole's pull, going round, not falling in or flying off.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "hole_orbit_scene")
    public static void theHoleOrbitSceneSetsThreeDecksCirclingTheNearestSmallBlackHole(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        Vec3 spawn = new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5);
        BlackHoles.Hole hole = OrbitScene.nearestSmall(space, spawn);
        helper.assertTrue(hole != null, "no small black hole within " + OrbitScene.HOLE_SEARCH_REGIONS + " regions of spawn");
        helper.assertTrue(hole.kindId().equals(BuiltinBlackHoles.SMALL.location()), "the hole found is a " + hole.kindId() + ", not a small one");
        int[] radii = OrbitScene.holeRadii(hole);
        List<long[]> forced = force(space, BlockPos.containing(hole.centre()), radii[radii.length - 1] + 16);
        double drag = Config.SHIP_CLOUD_DRAG.get();
        DebugAttractor.Attractor attractor = DebugAttractor.of(space);
        Runnable tidy = () -> {
            OrbitScene.removeAll(space, OrbitScene.HOLE_PREFIX);
            DebugAttractor.set(space, attractor);
            Config.SHIP_CLOUD_DRAG.set(drag);
            for (long[] chunk : forced) {
                space.setChunkForced((int) chunk[0], (int) chunk[1], false);
            }
        };
        // A while for the forced chunks to load, and with them any deck an earlier run left, which building takes away.
        helper.runAfterDelay(40, () -> {
            Config.SHIP_CLOUD_DRAG.set(0.0);
            DebugAttractor.set(space, null);
            OrbitScene.buildAtHole(space, hole, null, null);
            OrbitScene.buildAtHole(space, hole, null, null);
            // The test black hole's scene takes its own decks away, never these.
            OrbitScene.removeAll(space);
            List<ServerSubLevel> decks = new ArrayList<>();
            for (int r : radii) {
                ServerSubLevel deck = named(space, OrbitScene.deckName(OrbitScene.HOLE_PREFIX, r));
                if (deck != null) {
                    decks.add(deck);
                }
            }
            long all = holeDecks(space);
            boolean setOne = DebugAttractor.of(space) != null;
            if (decks.size() != radii.length || all != radii.length || setOne) {
                tidy.run();
                helper.fail(setOne ? "the scene set a test black hole, which it must leave alone round a real one"
                        : "built twice, the scene has " + all + " decks (" + decks.size() + " named for " + java.util.Arrays.toString(radii) + "), not " + radii.length);
                return;
            }
            helper.runAfterDelay(FLY_TICKS, () -> {
                StringBuilder read = new StringBuilder();
                String wrong = null;
                Vec3 c = hole.centre();
                for (int i = 0; i < radii.length; i++) {
                    ServerSubLevel deck = decks.get(i);
                    double want = OWNER_EDGES[i] * hole.edge();
                    Vector3d at = deck.logicalPose().position();
                    Vec3 out = new Vec3(at.x - c.x, at.y - c.y, at.z - c.z);
                    double r = out.length();
                    Vector3d v = RigidBodyHandle.of(deck).getLinearVelocity(new Vector3d());
                    Vec3 velocity = new Vec3(v.x, v.y, v.z);
                    double circular = OrbitMath.circularSpeed(hole.strength(), r);
                    double radial = velocity.dot(out.normalize());
                    read.append(String.format(Locale.ROOT, "%n  %s: %.2f blocks out (%.2f R; wanted %.2f), %.3f b/s (circular %.3f), radial %.3f",
                            deck.getName(), r, r / hole.edge(), want, velocity.length(), circular, radial));
                    if (wrong == null && Math.abs(r - want) > 0.1 * want) {
                        wrong = deck.getName() + " is " + String.format(Locale.ROOT, "%.2f", r) + " blocks out, not about " + want;
                    } else if (wrong == null && Math.abs(velocity.length() - circular) > 0.1 * circular) {
                        wrong = deck.getName() + " goes " + String.format(Locale.ROOT, "%.3f", velocity.length()) + " b/s, not its circle's " + circular;
                    } else if (wrong == null && Math.abs(radial) > 0.15 * circular) {
                        wrong = deck.getName() + " goes " + String.format(Locale.ROOT, "%.3f", radial) + " b/s straight in or out";
                    }
                }
                VoidReclaimer.LOGGER.info("Hole orbit scene round {} at {} (edge {}, GM {}):{}", hole.kindId(), c,
                        String.format(Locale.ROOT, "%.1f", hole.edge()), String.format(Locale.ROOT, "%.0f", hole.strength()), read);
                tidy.run();
                helper.assertTrue(wrong == null, wrong + read);
                helper.succeed();
            });
        });
    }

    /** The most ticks the scene may take to seat the player: it waits for the deck's field, which comes up in the generator's first tick. */
    private static final int MOST_SEAT_WAIT = 80;

    /**
     * {@code scene orbit hole aboard stand} (the owner's Build it on n1212c-idea-scene-aboard-stand) stands the player on the innermost
     * deck, held by its field, in place of seating them at its Helm: within {@link #MOST_SEAT_WAIT} ticks held, riding nothing, and
     * not the Helm's pilot.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "hole_orbit_scene_stand")
    public static void theHoleSceneAboardStandHoldsThePlayerOnTheDeck(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        Vec3 spawn = new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5);
        BlackHoles.Hole hole = OrbitScene.nearestSmall(space, spawn);
        helper.assertTrue(hole != null, "no small black hole within " + OrbitScene.HOLE_SEARCH_REGIONS + " regions of spawn");
        int[] radii = OrbitScene.holeRadii(hole);
        List<long[]> forced = force(space, BlockPos.containing(hole.centre()), radii[radii.length - 1] + 16);
        Vec3 view = OrbitScene.holeView(space, hole).at();
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, view.x, view.y, view.z);
        Runnable tidy = () -> {
            player.stopRiding();
            Holds.release(player);
            TestPlayers.remove(player);
            OrbitScene.removeAll(space, OrbitScene.HOLE_PREFIX);
            for (long[] chunk : forced) {
                space.setChunkForced((int) chunk[0], (int) chunk[1], false);
            }
        };
        ServerSubLevel[] deck = new ServerSubLevel[1];
        int[] waited = {0};
        helper.onEachTick(() -> {
            ServerSubLevel ship = deck[0];
            if (ship == null) {
                return;
            }
            HelmBlockEntity helm = OrbitRockScene.helm(space, ship);
            boolean seated = player.getVehicle() != null || helm != null && helm.pilot() == player;
            if (seated) {
                deck[0] = null;
                String where = "riding " + player.getVehicle() + ", Helm " + (helm == null ? "none" : "pilot " + helm.pilot());
                tidy.run();
                helper.fail("told to stand, the scene seated the player at the Helm of " + ship.getName() + ": " + where);
            } else if (Holds.isHeld(player)) {
                deck[0] = null;
                tidy.run();
                helper.succeed();
            } else if (++waited[0] >= MOST_SEAT_WAIT) {
                deck[0] = null;
                tidy.run();
                helper.fail("the scene did not stand the player on " + ship.getName() + " within " + MOST_SEAT_WAIT + " ticks: not held, riding nothing");
            }
        });
        helper.runAfterDelay(40, () -> {
            OrbitScene.buildAtHole(space, hole, new OrbitScene.Ride(false, radii[0], true), player);
            deck[0] = named(space, OrbitScene.deckName(OrbitScene.HOLE_PREFIX, radii[0]));
            if (deck[0] == null) {
                tidy.run();
                helper.fail("the scene built no deck " + OrbitScene.deckName(OrbitScene.HOLE_PREFIX, radii[0]));
            }
        });
    }

    /**
     * {@code scene orbit hole aboard} (the owner's Build it on n1212c-idea-orbit-scene-helm) seats the player at the Helm of the innermost
     * deck within {@link #MOST_SEAT_WAIT} ticks: riding that Helm's seat, the Helm's pilot, and not held standing on the deck.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "hole_orbit_scene_helm")
    public static void theHoleSceneAboardSeatsThePlayerAtTheHelm(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        Vec3 spawn = new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5);
        BlackHoles.Hole hole = OrbitScene.nearestSmall(space, spawn);
        helper.assertTrue(hole != null, "no small black hole within " + OrbitScene.HOLE_SEARCH_REGIONS + " regions of spawn");
        int[] radii = OrbitScene.holeRadii(hole);
        List<long[]> forced = force(space, BlockPos.containing(hole.centre()), radii[radii.length - 1] + 16);
        Vec3 view = OrbitScene.holeView(space, hole).at();
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, view.x, view.y, view.z);
        Runnable tidy = () -> {
            player.stopRiding();
            Holds.release(player);
            TestPlayers.remove(player);
            OrbitScene.removeAll(space, OrbitScene.HOLE_PREFIX);
            for (long[] chunk : forced) {
                space.setChunkForced((int) chunk[0], (int) chunk[1], false);
            }
        };
        ServerSubLevel[] deck = new ServerSubLevel[1];
        int[] waited = {0};
        // Each tick once built, at the test's top level: a runnable given again to runAfterDelay from inside itself is dropped.
        helper.onEachTick(() -> {
            ServerSubLevel ship = deck[0];
            if (ship == null) {
                return;
            }
            HelmBlockEntity helm = OrbitRockScene.helm(space, ship);
            if (helm != null && helm.pilot() == player && player.getVehicle() instanceof HelmSeat) {
                deck[0] = null;
                boolean held = Holds.isHeld(player);
                tidy.run();
                helper.assertTrue(!held, "seated at the Helm, the player should not be held standing on the deck too");
                helper.succeed();
            } else if (++waited[0] >= MOST_SEAT_WAIT) {
                deck[0] = null;
                String where = "riding " + player.getVehicle() + ", held " + Holds.isHeld(player) + ", Helm " + (helm == null ? "none" : "pilot " + helm.pilot());
                tidy.run();
                helper.fail("the scene did not seat the player at the Helm of " + ship.getName() + " within " + MOST_SEAT_WAIT + " ticks: " + where);
            }
        });
        // A while for the forced chunks to load, and with them any deck an earlier run left, which building takes away.
        helper.runAfterDelay(40, () -> {
            OrbitScene.buildAtHole(space, hole, new OrbitScene.Ride(false, radii[0]), player);
            deck[0] = named(space, OrbitScene.deckName(OrbitScene.HOLE_PREFIX, radii[0]));
            if (deck[0] == null) {
                tidy.run();
                helper.fail("the scene built no deck " + OrbitScene.deckName(OrbitScene.HOLE_PREFIX, radii[0]));
            }
        });
    }

    /** Forces every chunk within {@code r} blocks of {@code centre} each way, as the view above keeps them loaded. */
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

    private static long holeDecks(ServerLevel space) {
        return SubLevelContainer.getContainer(space).getAllSubLevels().stream()
                .filter(s -> !s.isRemoved() && s.getName() != null && s.getName().startsWith(OrbitScene.HOLE_PREFIX)).count();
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
