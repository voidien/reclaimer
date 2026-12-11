package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.debug.OrbitBurn;
import com.voidreclaimer.debug.OrbitScene;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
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

/**
 * {@code scene orbit launch aboard} (the owner's Build it on n1210u-idea-launch-aboard, {@code OrbitScene.buildLaunch} with a rider): the
 * player stands held on the launch deck, its burn is armed only {@link OrbitScene#ARM_AFTER_TICKS} ticks after the hold begins, and the
 * player stays held standing where it was put through the burn and after. It runs in a batch of its own: it builds round a real hole
 * another test may fly near.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class OrbitLaunchAboardGameTests {
    private OrbitLaunchAboardGameTests() {}

    /** Edges out: 5, as the launch GameTest, so the deck is soon round. */
    private static final double EDGES = 5;
    /** The most ticks the scene may take to hold the player: its field comes up in the generator's first tick. */
    private static final int MOST_WAIT = 80;
    /** Ticks from the hold to standing on the deck: the hold sets the body down over its first ticks, as the aboard scene's test allows. */
    private static final int SETTLE_TICKS = 10;
    /** Ticks ridden after the burn ends. */
    private static final int AFTER_TICKS = 100;

    /**
     * Held within {@link #MOST_WAIT} ticks; no burn before the hold nor for {@link OrbitScene#ARM_AFTER_TICKS} ticks after it; the burn
     * ends in orbit; held on the deck from the first tick, standing from {@link #SETTLE_TICKS}, through the burn and {@link #AFTER_TICKS}
     * ticks after, the feet within half a block of where they settled.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "hole_orbit_launch_aboard")
    public static void theLaunchAboardHoldsThePlayerThroughTheBurn(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        Vec3 spawn = new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5);
        BlackHoles.Hole hole = OrbitScene.nearestSmall(space, spawn);
        helper.assertTrue(hole != null, "no small black hole within " + OrbitScene.HOLE_SEARCH_REGIONS + " regions of spawn");
        int radius = (int) Math.round(EDGES * hole.edge());
        List<long[]> forced = force(space, BlockPos.containing(hole.centre()), radius + 16);
        Vec3 view = OrbitScene.holeView(space, hole).at();
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, view.x, view.y, view.z);
        ServerSubLevel[] deck = new ServerSubLevel[1];
        long[] heldAt = {-1};
        long[] armedAt = {-1};
        long[] endedAt = {-1};
        Vec3[] firstFeet = new Vec3[1];
        double[] mostOff = {0};
        int[] waited = {0};
        Runnable tidy = () -> {
            Holds.release(player);
            TestPlayers.remove(player);
            OrbitScene.removeAll(space, OrbitScene.LAUNCH_PREFIX);
            for (long[] chunk : forced) {
                space.setChunkForced((int) chunk[0], (int) chunk[1], false);
            }
        };
        // At the test's top level, so it runs every tick: the player's tick, which a test player is not given, as a client's would run.
        helper.onEachTick(() -> {
            ServerSubLevel ship = deck[0];
            if (ship == null) {
                return;
            }
            long now = space.getGameTime();
            boolean burning = OrbitBurn.burning(ship.getUniqueId());
            if (heldAt[0] < 0) {
                if (burning) {
                    deck[0] = null;
                    tidy.run();
                    helper.fail("the burn was armed before the player was held");
                    return;
                }
                if (!Holds.isHeld(player)) {
                    if (++waited[0] >= MOST_WAIT) {
                        deck[0] = null;
                        tidy.run();
                        helper.fail("the scene did not hold the player on " + ship.getName() + " within " + MOST_WAIT + " ticks: at " + player.position());
                    }
                    return;
                }
                heldAt[0] = now;
                firstFeet[0] = Holds.of(player).feet;
            }
            // The rule runs in the entity tick event, which a test player's own tick doesn't post; its move is its client's, run here.
            Holds.decide(player);
            player.doTick();
            Holds.travel(player);
            Hold hold = Holds.of(player);
            // Held from the first tick; standing once it has settled, before the burn.
            if (hold == null || !hold.ship.equals(ship.getUniqueId()) || !hold.grounded && now - heldAt[0] >= SETTLE_TICKS) {
                deck[0] = null;
                tidy.run();
                helper.fail(String.format(Locale.ROOT, "the player is not held standing on the deck %d ticks after the hold began (%s): %s",
                        now - heldAt[0], armedAt[0] < 0 ? "before the burn" : endedAt[0] < 0 ? "in the burn" : "after the burn",
                        hold == null ? "no hold" : "on " + hold.ship + " feet " + hold.feet + " standing " + hold.grounded));
                return;
            }
            if (now - heldAt[0] < SETTLE_TICKS) {
                firstFeet[0] = hold.feet;
            }
            mostOff[0] = now - heldAt[0] < SETTLE_TICKS ? 0 : Math.max(mostOff[0], hold.feet.distanceTo(firstFeet[0]));
            if (armedAt[0] < 0 && burning) {
                armedAt[0] = now;
                if (armedAt[0] - heldAt[0] < OrbitScene.ARM_AFTER_TICKS) {
                    deck[0] = null;
                    tidy.run();
                    helper.fail("the burn was armed " + (armedAt[0] - heldAt[0]) + " ticks after the hold, not " + OrbitScene.ARM_AFTER_TICKS);
                }
                return;
            }
            if (armedAt[0] >= 0 && endedAt[0] < 0 && !burning) {
                endedAt[0] = now;
                OrbitBurn.Ended ended = OrbitBurn.ended(ship.getUniqueId());
                if (ended == null || !ended.reached()) {
                    deck[0] = null;
                    tidy.run();
                    helper.fail("the burn did not end in orbit: " + ended);
                }
                return;
            }
            if (endedAt[0] >= 0 && now - endedAt[0] >= AFTER_TICKS) {
                deck[0] = null;
                VoidReclaimer.LOGGER.info("Orbit launch aboard: held {} ticks before the burn, burned {} ticks, rode {} after; feet moved at most {} on the deck",
                        armedAt[0] - heldAt[0], endedAt[0] - armedAt[0], AFTER_TICKS, String.format(Locale.ROOT, "%.3f", mostOff[0]));
                tidy.run();
                helper.assertTrue(mostOff[0] < 0.5, "the player's feet moved " + mostOff[0] + " blocks on the deck");
                helper.succeed();
            }
        });
        // A while for the forced chunks to load, and with them any deck an earlier run left, which building takes away.
        helper.runAfterDelay(40, () -> {
            OrbitScene.buildLaunch(space, hole, EDGES, player);
            deck[0] = named(space, OrbitScene.LAUNCH_PREFIX + radius);
            if (deck[0] == null) {
                tidy.run();
                helper.fail("the scene built no deck " + OrbitScene.LAUNCH_PREFIX + radius);
            }
        });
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
