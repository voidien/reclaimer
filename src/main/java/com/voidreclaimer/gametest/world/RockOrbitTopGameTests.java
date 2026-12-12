package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.AsteroidBody;
import com.voidreclaimer.asteroid.AsteroidChunkGenerator;
import com.voidreclaimer.asteroid.AsteroidField;
import com.voidreclaimer.blackhole.OrbitalComputer;
import com.voidreclaimer.flight.FlightPhysics;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.NaturalFields;
import com.voidreclaimer.space.NaturalGravity;
import com.voidreclaimer.space.SpawnHandler;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Rock-orbit lever A (the owner's pick of 2026-12-11): in a big rock's natural gravity a flying body's top speed rises to the speed of a
 * circle round the rock where it is, and the server's speed check allows it, so a body flying a giant's outer band is never pulled back;
 * nor is one that leaves the field at the raised top. Natural gravity runs only in its own batches on the test server
 * ({@link NaturalFields#pause}), so this one has its own.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RockOrbitTopGameTests {
    private RockOrbitTopGameTests() {}

    /** How far inside a giant's reach the flights start, in blocks: in its outer band, where the circle is fastest. */
    private static final double INSIDE = 30.0;
    /** The pace flown, as a share of the raised top where a flight starts: inside the check's tolerance (1.5) of the raised top. */
    private static final double PACE = 1.4;
    /** The least reach of the giant used, in blocks: in its band the raised top is well over a Drone's 10 b/s (12.7 b/s at 210). */
    private static final double LEAST_REACH = 240.0;

    /** A giant near the origin whose field alone reaches its outer band east of it, with no field and no black hole just past its reach. */
    @Nullable
    private static AsteroidBody giant(ServerLevel space) {
        AsteroidField field = new AsteroidField(space.getSeed(), SpawnHandler.spawnPosition(), AsteroidChunkGenerator.SPAWN_CLEARANCE);
        NaturalGravity.Rules rules = NaturalFields.rules();
        NaturalGravity.Cells cells = (cx, cy, cz) -> NaturalGravity.fieldsIn(field, cx, cy, cz, rules);
        for (int r = 0; r < 12; r++) {
            for (int cx = -r; cx <= r; cx++) {
                for (int cz = -r; cz <= r; cz++) {
                    for (int cy = -1; cy <= 0; cy++) {
                        if (Math.max(Math.abs(cx), Math.abs(cz)) != r) {
                            continue;
                        }
                        for (AsteroidBody body : field.bodiesIn(cx, cy, cz)) {
                            if (body.size() != AsteroidBody.Size.GIANT || body.maxExtent() * rules.reach() < LEAST_REACH) {
                                continue;
                            }
                            Vec3 band = band(body);
                            Vec3 past = edgeOf(body).add(2.0, 0.0, 0.0);
                            if (NaturalGravity.at(band, cells).size() == 1 && NaturalGravity.at(band.add(0.0, 0.0, 40.0), cells).size() == 1
                                    && NaturalGravity.at(past, cells).isEmpty() && NaturalGravity.at(past.add(40.0, 0.0, 0.0), cells).isEmpty()
                                    && !OrbitalComputer.inReach(space, band) && !OrbitalComputer.inReach(space, past.add(40.0, 0.0, 0.0))) {
                                return body;
                            }
                        }
                    }
                }
            }
        }
        return null;
    }

    /** {@code rock}'s field's edge, east of it. */
    private static Vec3 edgeOf(AsteroidBody rock) {
        return rock.center().add(rock.maxExtent() * NaturalFields.rules().reach(), 0.0, 0.0);
    }

    /** Where the flights start: {@link #INSIDE} blocks inside the edge, east of the rock, beside it (a sideways pull: zero-G, flying). */
    private static Vec3 band(AsteroidBody rock) {
        return edgeOf(rock).add(-INSIDE, 0.0, 0.0);
    }

    /** Puts the body's middle at {@code middle}, and gives back where its feet were put (its box can change size in its tick). */
    private static Vec3 place(ServerPlayer player, Vec3 middle) {
        player.setPos(middle.x, middle.y - player.getBbHeight() / 2.0, middle.z);
        return player.position();
    }

    /**
     * A body {@link #INSIDE} blocks within a giant's reach has the top speed of a circle there, as a flying body feels the pull (the field's
     * times {@code hoverWeightFactor}), over its own; flown across the band at {@link #PACE} times that, more than the check would allow its
     * own top, it is never pulled back. The same pace past the field, once the raise has eased off to its own top, is.
     */
    @GameTest(template = "empty", batch = "natural_gravity_rock_top")
    public static void aBodyInAGiantsOuterBandFliesAtTheRaisedTop(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        AsteroidBody giant = giant(space);
        helper.assertTrue(giant != null, "no giant rock with an outer band of its own within 12 cells of the origin");
        Vec3 start = band(giant);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, start.x, start.y, start.z);
        place(player, start);
        // Its own top, not Handling.of: that keeps what it read of the fields for this tick and place, natural gravity paused.
        double own = Handling.unburned(player).maxSpeed();
        NaturalFields.pause(false);
        try {
            helper.assertTrue(ThrusterFlight.isActive(player), "the body beside the giant does not fly by thrusters");
            double felt = Config.NATURAL_GRAVITY_STRENGTH.get() * GravityField.NORMAL * Config.HOVER_WEIGHT_FACTOR.get();
            double raised = Handling.of(player).maxSpeed();
            double expected = FlightPhysics.rockTop(own, felt, start.distanceTo(giant.center()), Config.ROCK_ORBIT_TOP_SHARE.get());
            helper.assertTrue(raised > own && Math.abs(raised - expected) < 1e-9, "the top speed " + raised * 20 + " b/s, " + start.distanceTo(giant.center())
                    + " blocks from the giant's middle, is not the felt circle's " + expected * 20 + " b/s over its own " + own * 20);
            double step = raised * PACE;
            double tolerance = Config.SPEED_CHECK_TOLERANCE.get();
            helper.assertTrue(step * 20 > FlightPhysics.allowedDistance(20, own, tolerance, 1.0) + 1.0,
                    "the pace " + step * 20 + " b/s is within what the check allows the body's own top, so this proves nothing");
            Vec3 at = start;
            for (int i = 0; i < 40; i++) {
                at = at.add(0.0, 0.0, step);
                Vec3 put = place(player, at);
                player.doTick();
                helper.assertTrue(player.position().distanceTo(put) < 1.0E-6, "flying the giant's band at " + step * 20 + " b/s it was pulled back at tick " + i
                        + " from " + put + " to " + player.position() + " (raised top " + raised * 20 + " b/s)");
            }
            // Past the field, once the raise has eased off, the same pace is beyond the body's own top: the check pulls it back.
            Vec3 past = edgeOf(giant).add(40.0, 0.0, 0.0);
            player.teleportTo(past.x, past.y - player.getBbHeight() / 2.0, past.z);
            for (int i = 0; i < 3 * easeTicks(); i++) {
                player.doTick();
            }
            helper.assertTrue(Handling.of(player).maxSpeed() == own, "past the field the top is " + Handling.of(player).maxSpeed() * 20 + " b/s, not its own " + own * 20);
            Vec3 away = past;
            int pulledAt = -1;
            for (int i = 0; i < 60 && pulledAt < 0; i++) {
                away = away.add(0.0, 0.0, step);
                Vec3 put = place(player, away);
                player.doTick();
                if (player.position().distanceTo(put) > 1.0E-6) {
                    pulledAt = i;
                }
            }
            helper.assertTrue(pulledAt >= 0, "past the giant's field a pace of " + step * 20 + " b/s, over its own top " + own * 20 + ", was never pulled back");
            helper.succeed();
        } finally {
            NaturalFields.pause(true);
            TestPlayers.remove(player);
        }
    }

    /** The ticks of {@code flight.rockOrbitEaseSeconds} as it is set now. */
    private static int easeTicks() {
        return (int) Math.round(Config.ROCK_ORBIT_EASE_SECONDS.get() * 20);
    }

    /** What a flight out of a giant's field saw past its edge: each tick's step and the top speed after it, blocks a tick. */
    private record Leaving(List<Double> steps, List<Double> tops, double lastInside) {}

    /**
     * Flies the body out of {@code giant}'s field from its band, straight out: inside at {@link #PACE} times the raised top where it starts,
     * past the edge at {@code paceOut} times its top as it eases off, for {@code outside} ticks; fails the test, and gives null, if it is
     * pulled back.
     */
    @Nullable
    private static Leaving leave(GameTestHelper helper, AsteroidBody giant, ServerPlayer player, double paceOut, int outside) {
        Vec3 at = band(giant);
        double reach = edgeOf(giant).distanceTo(giant.center());
        double fast = Handling.of(player).maxSpeed() * PACE;
        List<Double> steps = new ArrayList<>();
        List<Double> tops = new ArrayList<>();
        double lastInside = Double.NaN;
        for (int i = 0; i < 200 && tops.size() < outside; i++) {
            boolean in = at.distanceTo(giant.center()) < reach;
            double step = in ? fast : Handling.of(player).maxSpeed() * paceOut;
            at = at.add(step, 0.0, 0.0);
            Vec3 put = place(player, at);
            player.doTick();
            if (player.position().distanceTo(put) > 1.0E-6) {
                helper.fail("leaving the giant's field it was pulled back at tick " + i + " from " + put + " to " + player.position() + ", "
                        + at.distanceTo(giant.center()) + " blocks from its middle, the field's edge at " + reach + ", stepping " + step * 20 + " b/s"
                        + " (tops past the edge so far " + tops + ")");
                return null;
            }
            if (at.distanceTo(giant.center()) < reach) {
                lastInside = Handling.of(player).maxSpeed();
            } else {
                steps.add(step);
                tops.add(Handling.of(player).maxSpeed());
            }
        }
        helper.assertTrue(tops.size() >= outside, "the body never left the field: at " + at);
        return new Leaving(steps, tops, lastInside);
    }

    /**
     * A body flown out of a giant's field at {@link #PACE} times the raised top, then on at its top as that eases off, is not pulled back:
     * the check allows the highest top of its window. The top eases off cushioned (the owner's note on n1211w-da-rock-top-edge): still most
     * of the raise a tick past the edge, never a fifth of it gone in one tick, 95% gone by {@code rockOrbitEaseSeconds} and all of it soon
     * after.
     */
    @GameTest(template = "empty", batch = "natural_gravity_rock_top")
    public static void aBodyLeavingAGiantsFieldEasesOffAndIsNotPulledBack(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        AsteroidBody giant = giant(space);
        helper.assertTrue(giant != null, "no giant rock with an outer band of its own within 12 cells of the origin");
        // The other test's start: each runs whole within one tick, and removes its player.
        Vec3 start = band(giant);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, start.x, start.y, start.z);
        place(player, start);
        // Its own top, not Handling.of: that keeps what it read of the fields for this tick and place, natural gravity paused.
        double own = Handling.unburned(player).maxSpeed();
        NaturalFields.pause(false);
        try {
            helper.assertTrue(Handling.of(player).maxSpeed() > own, "the top speed at " + start + " is not raised over its own " + own * 20);
            Leaving left = leave(helper, giant, player, 1.0, 3 * easeTicks());
            if (left == null) {
                return;
            }
            double raise = left.lastInside() - own;
            List<Double> tops = left.tops();
            helper.assertTrue(tops.get(0) - own > 0.5 * raise, "a tick past the edge the top was " + tops.get(0) * 20 + " b/s, from " + left.lastInside() * 20
                    + " over its own " + own * 20 + ": cut, not eased");
            double before = left.lastInside();
            for (int i = 0; i < tops.size(); i++) {
                double drop = before - tops.get(i);
                helper.assertTrue(drop >= -1e-9 && drop <= 0.25 * raise, "tick " + i + " past the edge the top went from " + before * 20 + " to "
                        + tops.get(i) * 20 + " b/s, of a raise of " + raise * 20 + ": " + tops);
                before = tops.get(i);
            }
            helper.assertTrue(tops.get(easeTicks()) - own < 0.05 * raise, "at the ease's seconds the top was still " + tops.get(easeTicks()) * 20 + " b/s over its own "
                    + own * 20 + ": " + tops);
            helper.assertTrue(tops.get(tops.size() - 1) == own, "the raise never ran out: " + tops);
            helper.succeed();
        } finally {
            NaturalFields.pause(true);
            TestPlayers.remove(player);
        }
    }

    /**
     * With a long ease ({@code rockOrbitEaseSeconds} 5) and a big raise ({@code rockOrbitTopShare} 4), a body flown out of the field at
     * {@link #PACE} times its top as that eases off is never pulled back: whole windows past the edge go further than the top at their
     * end allows, so only the highest top over the window lets them through.
     */
    @GameTest(template = "empty", batch = "natural_gravity_rock_top_long_ease")
    public static void aLongEaseIsAllowedTheHighestTopOfItsWindow(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        AsteroidBody giant = giant(space);
        helper.assertTrue(giant != null, "no giant rock with an outer band of its own within 12 cells of the origin");
        Vec3 start = band(giant);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, start.x, start.y, start.z);
        place(player, start);
        double own = Handling.unburned(player).maxSpeed();
        Config.ROCK_ORBIT_EASE_SECONDS.set(5.0);
        Config.ROCK_ORBIT_TOP_SHARE.set(4.0);
        NaturalFields.pause(false);
        try {
            Leaving left = leave(helper, giant, player, PACE, 60);
            if (left == null) {
                return;
            }
            double tolerance = Config.SPEED_CHECK_TOLERANCE.get();
            boolean beyondItsEnd = false;
            for (int i = 0; i + 20 <= left.steps().size() && !beyondItsEnd; i++) {
                double moved = left.steps().subList(i, i + 20).stream().mapToDouble(Double::doubleValue).sum();
                beyondItsEnd = moved > FlightPhysics.allowedDistance(20, left.tops().get(i + 19), tolerance, 1.0);
            }
            helper.assertTrue(beyondItsEnd, "no window past the edge went further than the top at its end allows, so this proves nothing: steps "
                    + left.steps() + ", tops " + left.tops() + ", own " + own);
            helper.succeed();
        } finally {
            putBack();
            TestPlayers.remove(player);
        }
    }

    private static void putBack() {
        NaturalFields.pause(true);
        Config.ROCK_ORBIT_EASE_SECONDS.set(Config.ROCK_ORBIT_EASE_SECONDS.getDefault());
        Config.ROCK_ORBIT_TOP_SHARE.set(Config.ROCK_ORBIT_TOP_SHARE.getDefault());
    }

    @AfterBatch(batch = "natural_gravity_rock_top_long_ease")
    public static void putBackAfterTheLongEase(ServerLevel level) {
        putBack();
    }

    /**
     * A level unloading takes what Handling keeps for its players with it: a client level holds its players, so what is kept for a
     * player of a level gone must not outlive it (the review of 2026-12-11). The unload is told for the test's own level, and only
     * Handling hears it here.
     */
    @GameTest(template = "empty")
    public static void aLevelUnloadingForgetsWhatHandlingKeepsForItsPlayers(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 120.0, 0.5);
        try {
            Handling.of(player);
            helper.assertTrue(Handling.keeps(player), "Handling kept nothing for a player it was asked about");
            Handling.forgetOnUnload(space);
            helper.assertFalse(Handling.keeps(player), "Handling still keeps a look for a player of a level that unloaded");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }
}
