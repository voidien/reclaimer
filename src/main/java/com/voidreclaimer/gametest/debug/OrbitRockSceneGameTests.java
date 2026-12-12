package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.OrbitalComputer;
import com.voidreclaimer.debug.OrbitRockScene;
import com.voidreclaimer.debug.OrbitScene;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.GravimeterPayload;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.space.NaturalFields;
import com.voidreclaimer.space.SpawnHandler;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Locale;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

/**
 * {@code scene orbit rock aboard} (the owner's Build it on n1211w-idea-scene-orbit-rock-aboard, {@link OrbitRockScene}): the deck stands
 * by the big rock found, inside its field, with a lit Artificial Mass and a Helm aboard, the player seated at that Helm, and the deck goes
 * round the rock at the circle's speed for the pull it feels, so the Orbital Computer sends its pilot the vessel's orbit round that rock.
 * A batch of its own: it lets natural gravity run, which the other tests keep paused.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OrbitRockSceneGameTests {
    private OrbitRockSceneGameTests() {}

    /** The most ticks the scene may take to seat the player: its mass lights in its first ticks, and it waits {@link OrbitRockScene#SEAT_AFTER_TICKS}. */
    private static final int MOST_WAIT = 120;
    /** Ticks after the seat before the speed is read: the launch is given in the ship layer's next step. */
    private static final int LAUNCH_TICKS = 5;

    @GameTest(template = "empty", timeoutTicks = 300, batch = "natural_gravity_orbit_rock_scene")
    public static void theRockSceneSeatsYouOnALitDeckGoingRoundTheRock(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        OrbitRockScene.Site site = OrbitRockScene.nearest(space, SpawnHandler.spawnPosition());
        helper.assertTrue(site != null, "no big rock with a field of its own within " + OrbitRockScene.SEARCH_CELLS + " cells of spawn");
        TestAreas.inEntityTickingArea(helper, space, site.middle(), 2, () -> {
            ServerPlayer made = TestPlayers.survivalInDeepSpace(helper, site.middle().getX() + 14.5, site.middle().getY() + 2, site.middle().getZ() + 0.5);
            // A cross-dimension teleport can hand the server a fresh ServerPlayer for the same player (AeronauticsGameTests.pilot).
            ServerPlayer current = space.getServer().getPlayerList().getPlayer(made.getUUID());
            ServerPlayer pilot = current != null ? current : made;
            NaturalFields.pause(false);
            Runnable tidy = () -> {
                NaturalFields.pause(true);
                pilot.stopRiding();
                TestPlayers.remove(pilot);
                OrbitScene.removeAll(space, OrbitScene.ROCK_PREFIX);
            };
            ServerSubLevel deck = OrbitRockScene.build(space, site, pilot);
            if (deck == null) {
                tidy.run();
                helper.fail("the rock deck did not assemble at " + site.middle());
                return;
            }
            waitForSeat(helper, space, site, deck, pilot, tidy, 0);
        });
    }

    /** Each tick, a new task each time, until the pilot sits in a Helm's seat or {@link #MOST_WAIT} ticks have gone. */
    private static void waitForSeat(GameTestHelper helper, ServerLevel space, OrbitRockScene.Site site, ServerSubLevel deck, ServerPlayer pilot,
                                    Runnable tidy, int waited) {
        helper.runAfterDelay(1, () -> {
            if (!(pilot.getVehicle() instanceof HelmSeat)) {
                if (waited >= MOST_WAIT) {
                    tidy.run();
                    helper.fail("the scene did not seat the player within " + MOST_WAIT + " ticks: at " + pilot.position()
                            + ", the mass " + (OrbitRockScene.lit(space, deck) ? "lit" : "dark"));
                    return;
                }
                waitForSeat(helper, space, site, deck, pilot, tidy, waited + 1);
                return;
            }
            helper.runAfterDelay(LAUNCH_TICKS, () -> check(helper, space, site, deck, pilot, tidy));
        });
    }

    private static void check(GameTestHelper helper, ServerLevel space, OrbitRockScene.Site site, ServerSubLevel deck, ServerPlayer pilot, Runnable tidy) {
        try {
            helper.assertTrue(!deck.isRemoved() && OrbitRockScene.deckName(site).equals(deck.getName()),
                    "the deck is " + deck.getName() + (deck.isRemoved() ? ", removed" : "") + ", not " + OrbitRockScene.deckName(site));
            helper.assertTrue(OrbitRockScene.lit(space, deck), "no lit Artificial Mass aboard " + deck.getName());
            HelmBlockEntity helm = OrbitRockScene.helm(space, deck);
            helper.assertTrue(helm != null, "no Helm aboard " + deck.getName());
            helper.assertTrue(helm.pilot() == pilot, "the Helm's pilot is " + helm.pilot() + ", not the player");
            Vector3d m = deck.logicalPose().position();
            Vec3 middle = new Vec3(m.x, m.y, m.z);
            // On the circle it was set on: as far from the rock's middle, and level with where it was built (it has gone some way round).
            helper.assertTrue(Math.abs(middle.distanceTo(site.rock().center()) - site.radius()) < 1.5 && Math.abs(middle.y - site.middle().getY() - 0.5) < 1.5,
                    String.format(Locale.ROOT, "the deck's middle is at %s, %.2f blocks from the rock's middle, not on the circle of %.2f through %s",
                            middle, middle.distanceTo(site.rock().center()), site.radius(), site.middle()));
            GravimeterPayload.Vessel vessel = OrbitalComputer.vessel(pilot).orElse(null);
            helper.assertTrue(vessel != null && vessel.hole() == null && vessel.rock() != null
                            && vessel.rock().centre().distanceTo(site.rock().center()) < 1.0,
                    "the pilot's vessel orbit is " + vessel + ", not round the rock at " + site.rock().center());
            double circle = Math.sqrt(vessel.rock().acceleration() * vessel.at().subtract(vessel.rock().centre()).horizontalDistance());
            double speed = vessel.velocity().length();
            Vec3 out = vessel.at().subtract(vessel.rock().centre());
            helper.assertTrue(circle > 0.0 && Math.abs(speed - circle) < 0.1 * circle && Math.abs(vessel.velocity().dot(out.normalize())) < 0.1 * circle,
                    String.format(Locale.ROOT, "the deck goes %s (%.3f b/s), not along the circle at %.3f b/s", vessel.velocity(), speed, circle));
            helper.succeed();
        } finally {
            tidy.run();
        }
    }
}
