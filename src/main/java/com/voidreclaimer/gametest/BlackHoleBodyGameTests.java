package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoleGravity;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.flight.GForceMeter;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.flight.ShipFrame;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.registry.ModAttachments;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * A black hole pulls a body's flight (black holes Phase 2, {@link BlackHoleGravity}), and the dampener does not hold it against the pull
 * (the owner's answer of 2026-11-13): only thrust stronger than the pull gets a body out.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlackHoleBodyGameTests {
    private BlackHoleBodyGameTests() {}

    private static final FlightInput FORWARD = FlightInput.of(true, false, false, false, false, false);

    /**
     * Through a real body by the black hole nearest spawn: idle at ten edge radii, where the pull is under a quarter of its thrust, the
     * dampener holds it still (the owner's answer of 2026-11-14, {@code FlightPhysics.holdsAgainst}); idle where the pull is half its
     * thrust, it is pulled GM over the distance squared toward the middle each tick, and ten ticks pull it ten times as fast, with the
     * dampener on; thrusting away it gets out where the pull is a quarter of its thrust
     * and is pulled in where the pull is twice; and its G-force meter counts the pull as gravity, so a body falling in feels none of it.
     * The pull test's batch, so the mass test never changes the black hole under it. A way out free of dust, whose drag would slow it.
     */
    @GameTest(template = "empty", batch = "black_hole_pull")
    public static void aBlackHolePullsABodyPastTheDampener(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        Vec3 centre = hole.centre();
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, centre.x, centre.y, centre.z + 10 * hole.edge());
        try {
            player.setData(ModAttachments.ENERGY, new EnergyData(50f, player.getData(ModAttachments.ENERGY).capacity(), false));
            FlightStats stats = Handling.of(player);
            double accel = stats.acceleration();
            // GM in blocks cubed a tick squared.
            double gm = hole.strength() / (FlightStats.TICKS_PER_SECOND * FlightStats.TICKS_PER_SECOND);
            double out = 10 * hole.edge();
            double escapes = Math.sqrt(gm / (accel / 4));
            double pulled = Math.sqrt(gm / (accel / 2));
            double trapped = Math.sqrt(gm / (accel * 2));
            helper.assertTrue(trapped > hole.edge() && escapes < hole.reach(), "the body's thrust puts the test's places off the pull: "
                    + trapped + " and " + escapes + " blocks for an edge of " + hole.edge());
            Vec3 away = clearWay(space, centre, out, pulled, escapes, trapped);
            helper.assertTrue(away != null, "no way out of the black hole free of dust");
            player.setYRot((float) Math.toDegrees(Math.atan2(-away.x, away.z)));
            player.setXRot(0f);

            place(player, centre.add(away.scale(out)));
            double weak = gm / (out * out);
            helper.assertTrue(weak < accel / 4 && out < hole.reach(), "the pull at " + out + " blocks is " + weak + " a tick, not under a quarter"
                    + " of the body's thrust " + accel);
            Vec3 held = Vec3.ZERO;
            for (int i = 0; i < 10; i++) {
                held = ThrusterFlight.step(player, held, FlightInput.NONE);
            }
            helper.assertTrue(held.length() < 1.0e-9, "the dampener didn't hold an idle body against a pull under a quarter of its thrust: "
                    + held + " after ten ticks at " + out + " blocks");

            place(player, centre.add(away.scale(pulled)));
            double expected = gm / (pulled * pulled);
            Vec3 one = ThrusterFlight.step(player, Vec3.ZERO, FlightInput.NONE);
            Vec3 ten = Vec3.ZERO;
            for (int i = 0; i < 10; i++) {
                ten = ThrusterFlight.step(player, ten, FlightInput.NONE);
            }
            String seen = String.format(Locale.ROOT, "%.1f blocks out from a %s of edge %.1f: one tick %.5f in, %.5f across; ten ticks %.5f in;"
                    + " expected %.5f a tick", pulled, hole.kindId(), hole.edge(), -one.dot(away), across(one, away), -ten.dot(away), expected);
            VoidReclaimer.LOGGER.info("BLACK HOLE body: {}", seen);
            helper.assertTrue(Math.abs(-one.dot(away) - expected) < 0.01 * expected && across(one, away) < 0.01 * expected,
                    "an idle body wasn't pulled toward the middle: " + seen);
            helper.assertTrue(Math.abs(-ten.dot(away) - 10 * expected) < 0.1 * expected && across(ten, away) < 0.1 * expected,
                    "the dampener held a body against the pull: " + seen);

            Vec3 felt = GForceMeter.pull(player);
            Vec3 pull = BlackHoleGravity.perTick(player);
            helper.assertTrue(pull.length() > 0.99 * expected && felt.subtract(pull).length() < 1.0e-9,
                    "the G-force meter doesn't count the pull as gravity: it read " + felt + " for a pull of " + pull);

            place(player, centre.add(away.scale(escapes)));
            Vec3 free = ThrusterFlight.step(player, Vec3.ZERO, FORWARD);
            for (int i = 1; i < 10; i++) {
                free = ThrusterFlight.step(player, free, FORWARD);
            }
            helper.assertTrue(Math.abs(free.dot(away) - 10 * (accel - accel / 4)) < 0.02 * 10 * accel,
                    "thrust four times the pull didn't get the body out: " + free + " at " + escapes + " blocks");

            place(player, centre.add(away.scale(trapped)));
            Vec3 lost = ThrusterFlight.step(player, Vec3.ZERO, FORWARD);
            for (int i = 1; i < 10; i++) {
                lost = ThrusterFlight.step(player, lost, FORWARD);
            }
            helper.assertTrue(Math.abs(lost.dot(away) + 10 * (2 * accel - accel)) < 0.02 * 10 * accel,
                    "a pull twice the thrust didn't pull the body in: " + lost + " at " + trapped + " blocks");
        } finally {
            TestPlayers.remove(player);
        }
        helper.succeed();
    }

    /**
     * The fall is not capped at the top speed (the owner's answer of 2026-11-14, {@code FlightPhysics.fallingTop}), and the server's
     * speed check widens to match ({@code BlackHoleGravity.mostFall}): a real body, idle with its dampener on, falls from where the pull
     * is half its thrust to two and a half edge radii (short of the inner band, where it would wear), moved each tick as its client
     * would move it, and the server ticks it. It goes past its top speed, as fast as the fall's sum says, and is never pulled back.
     */
    @GameTest(template = "empty", batch = "black_hole_pull")
    public static void aFallGoesPastTheTopSpeedAndTheServerLetsIt(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        Vec3 centre = hole.centre();
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, centre.x, centre.y, centre.z + 10 * hole.edge());
        try {
            player.setData(ModAttachments.ENERGY, new EnergyData(50f, player.getData(ModAttachments.ENERGY).capacity(), false));
            FlightStats stats = Handling.of(player);
            double gm = hole.strength() / (FlightStats.TICKS_PER_SECOND * FlightStats.TICKS_PER_SECOND);
            double from = Math.sqrt(gm / (stats.acceleration() / 2));
            double to = 2.5 * hole.edge();
            double expected = Math.sqrt(2 * gm * (1 / to - 1 / from));
            helper.assertTrue(from > to && from < hole.reach() && expected > 1.2 * stats.maxSpeed(), "the body's thrust puts the fall off the"
                    + " test: from " + from + " to " + to + " blocks, a fall of " + expected + " a tick for a top speed of " + stats.maxSpeed());
            double[] along = new double[12];
            for (int i = 0; i < along.length; i++) {
                along[i] = to + (from - to) * i / (along.length - 1);
            }
            Vec3 away = clearWay(space, centre, along);
            helper.assertTrue(away != null, "no way into the black hole free of dust");
            place(player, centre.add(away.scale(from)));
            player.getData(ModAttachments.FLIGHT_TRACKER).clear();
            Vec3 v = Vec3.ZERO;
            double fastest = 0.0;
            int ticks = 0;
            for (; ticks < 2000 && player.getBoundingBox().getCenter().distanceTo(centre) > to; ticks++) {
                v = ThrusterFlight.step(player, v, FlightInput.NONE);
                fastest = Math.max(fastest, v.length());
                Vec3 next = player.position().add(v);
                player.setPos(next.x, next.y, next.z);
                player.doTick();
                helper.assertTrue(player.position().distanceTo(next) < 1.0E-6, "the server pulled a falling body back on tick " + ticks + ", going "
                        + v.length() + " a tick: " + player.position() + " for " + next);
            }
            var checks = player.getData(ModAttachments.FLIGHT_TRACKER).stats();
            String seen = String.format(Locale.ROOT, "%s of edge %.1f: from %.1f to %.1f blocks in %d ticks, fastest %.3f a tick (top speed %.3f),"
                    + " the fall's sum %.3f; %d checks, %d pulled back", hole.kindId(), hole.edge(), from, to, ticks, fastest, stats.maxSpeed(),
                    expected, checks.checks(), checks.pullBacks());
            VoidReclaimer.LOGGER.info("BLACK HOLE fall: {}", seen);
            helper.assertTrue(fastest > 1.2 * stats.maxSpeed() && Math.abs(fastest - expected) < 0.1 * expected,
                    "the fall was capped, or not the fall's sum: " + seen);
            helper.assertTrue(checks.checks() > 0 && checks.pullBacks() == 0, "the speed check didn't watch the fall, or pulled it back: " + seen);
        } finally {
            TestPlayers.remove(player);
        }
        helper.succeed();
    }

    /**
     * A body in a ship's frame falls with the ship: a ship in a black hole's reach is pulled by it ({@code BlackHolePull}), so the
     * dampener holds the body to the ship and the pull goes on after it ({@code ThrusterFlight.step}'s framed branch, which no test
     * ran). Ten edge radii out, where the pull is under a quarter of the body's thrust and the dampener holds a free body still, a body
     * held on a deck is pulled all the same, by the pull, on top of the deck's own speed.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_pull")
    public static void aBodyInAShipsFrameFallsWithItWhereTheDampenerHoldsAFreeBody(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        Vec3 centre = hole.centre();
        double out = 10 * hole.edge();
        Vec3 away = clearWay(space, centre, out);
        helper.assertTrue(away != null, "no way out of the black hole free of dust");
        BlockPos at = BlockPos.containing(centre.add(away.scale(out)));
        NaniteGameTests.inEntityTickingArea(helper, space, at, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, at, 2, new Quaterniond(), (level, top) -> {});
            ServerPlayer framed = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5);
            ServerPlayer free = TestPlayers.survivalInDeepSpace(helper, at.getX() + 6.5, at.getY() + 1.0, at.getZ() + 0.5);
            boolean aboard;
            boolean alone;
            Vec3 frame;
            Vec3 pull;
            double thrust;
            Vec3 fell;
            Vec3 held;
            try {
                for (ServerPlayer player : new ServerPlayer[] {framed, free}) {
                    player.setData(ModAttachments.ENERGY, new EnergyData(50f, player.getData(ModAttachments.ENERGY).capacity(), false));
                }
                HeldDecks.heldAt(space, deck, framed, deck.local(0, 0, 0));
                ShipFrame.tick(framed);
                ShipFrame.tick(free);
                aboard = ShipFrame.ship(framed) == deck.ship();
                alone = ShipFrame.ship(free) == null;
                frame = ShipFrame.speed(framed);
                pull = BlackHoleGravity.perTick(framed);
                thrust = Handling.of(framed).acceleration();
                fell = ThrusterFlight.step(framed, frame, FlightInput.NONE).subtract(frame);
                held = ThrusterFlight.step(free, Vec3.ZERO, FlightInput.NONE);
            } finally {
                deck.remove(space);
                TestPlayers.remove(framed);
                TestPlayers.remove(free);
            }
            String facts = String.format(Locale.ROOT, "%.1f blocks out from a %s of edge %.1f: the pull is %s a tick for a thrust of %.5f; the body in the ship's"
                    + " frame, going with the ship at %s, was moved %s from it; a free body was moved %s", out, hole.kindId(), hole.edge(), pull, thrust,
                    frame, fell, held);
            VoidReclaimer.LOGGER.info("BLACK HOLE framed: {}", facts);
            helper.assertTrue(aboard && alone, "the held body is not in the deck's frame, or the free one is: " + facts);
            helper.assertTrue(pull.length() > 1.0e-6 && pull.length() < thrust / 4, "the pull is not one the dampener holds a free body against: " + facts);
            helper.assertTrue(held.length() < 1.0e-9, "the dampener did not hold a free body against the pull: " + facts);
            helper.assertTrue(fell.subtract(pull).length() < 1.0e-9, "the body in the ship's frame did not fall with the ship by the pull: " + facts);
            helper.succeed();
        });
    }

    /**
     * A body in the frame of a deck that falls into a black hole flies by the deck's speed now, not by what it averaged over the last
     * second (L154, black holes Phase 5): the frame's speed is an average over 20 ticks ({@code ShipMotion.speedAt}), which three edge
     * radii out ran 5 b/s behind a deck the pull sped up, so the body drifted toward the deck's far wall. The frame adds back what the
     * pull added over half the window ({@code ShipFrame.fallLag}). Its own batch: the deck falls freely for over a second.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_frame_lag")
    public static void aBodyInAFallingDecksFrameKeepsUpWithTheDeck(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        Vec3 centre = hole.centre();
        double out = 3 * hole.edge();
        BlockPos at = BlockPos.containing(centre.add(-out, 0, 0));
        NaniteGameTests.inEntityTickingArea(helper, space, at, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, at, 2, new Quaterniond(), (level, top) -> {});
            ServerPlayer framed = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5);
            HeldDecks.heldAt(space, deck, framed, deck.local(0, 0, 0));
            helper.startSequence().thenExecuteFor(FRAME_LAG_TICKS, () -> ShipFrame.tick(framed)).thenExecute(() -> {
                String facts;
                boolean falls;
                int window;
                double off;
                double plainOff;
                double toward;
                try {
                    ShipFrame.tick(framed);
                    falls = ShipFrame.fallsWith(framed);
                    window = com.voidreclaimer.body.ShipMotion.window(space, deck.ship());
                    double perSecond = FlightStats.TICKS_PER_SECOND;
                    Vec3 frame = ShipFrame.speed(framed).scale(perSecond);
                    Vec3 plain = com.voidreclaimer.body.ShipMotion.speedAt(space, deck.ship(), framed.position()).scale(perSecond);
                    org.joml.Vector3d v = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(deck.ship()).getLinearVelocity(new org.joml.Vector3d());
                    Vec3 real = new Vec3(v.x, v.y, v.z);
                    var middle = deck.ship().logicalPose().position();
                    Vec3 pull = BlackHoleGravity.perTickAt(space, new Vec3(middle.x(), middle.y(), middle.z())).scale(perSecond);
                    off = frame.distanceTo(real);
                    plainOff = plain.distanceTo(real);
                    toward = real.dot(centre.subtract(new Vec3(middle.x(), middle.y(), middle.z())).normalize());
                    facts = String.format(Locale.ROOT, "%.1f blocks out from a %s of edge %.1f, after %d ticks: the deck goes %s b/s (%.2f toward the middle),"
                            + " the frame %s (%.3f off), the plain %d-tick average %s (%.3f off); the pull adds %s b/s a tick, so a lag of half the window"
                            + " leaves %.3f and one of (window - 1) / 2 leaves %.3f", out, hole.kindId(), hole.edge(), FRAME_LAG_TICKS, real, toward, frame, off,
                            window, plain, plainOff, pull, plain.add(pull.scale(window / 2.0)).distanceTo(real),
                            plain.add(pull.scale((window - 1) / 2.0)).distanceTo(real));
                } finally {
                    deck.remove(space);
                    TestPlayers.remove(framed);
                }
                VoidReclaimer.LOGGER.info("BLACK HOLE frame lag: {}", facts);
                helper.assertTrue(falls, "the body's frame does not fall with the black hole's pull: " + facts);
                helper.assertTrue(toward > 5.0, "the deck did not fall fast enough toward the black hole to tell a lag: " + facts);
                helper.assertTrue(plainOff > 2.0, "the plain average did not lag the falling deck, so this test proves nothing: " + facts);
                helper.assertTrue(off < 0.5, "the body's frame lags the falling deck: " + facts);
                helper.succeed();
            });
        });
    }

    /** How many ticks the deck of {@link #aBodyInAFallingDecksFrameKeepsUpWithTheDeck} falls with its body framed: past the 20-tick window. */
    private static final int FRAME_LAG_TICKS = 25;

    /** A way out of the black hole along which the places at these distances are all free of dust, or null. */
    @Nullable
    private static Vec3 clearWay(ServerLevel space, Vec3 centre, double... distances) {
        DustField field = DustField.of(space);
        Vec3[] ways = {new Vec3(0, 0, 1), new Vec3(0, 0, -1), new Vec3(1, 0, 0), new Vec3(-1, 0, 0)};
        for (Vec3 way : ways) {
            boolean clear = true;
            for (double distance : distances) {
                clear &= field == null || field.sample(centre.add(way.scale(distance))).density() <= 0.0;
            }
            if (clear) {
                return way;
            }
        }
        return null;
    }

    /** Puts the middle of {@code player}'s box at {@code at}, where the pull is read. */
    private static void place(ServerPlayer player, Vec3 at) {
        player.setPos(at.x, at.y - player.getBbHeight() / 2.0, at.z);
    }

    private static double across(Vec3 velocity, Vec3 way) {
        return velocity.subtract(way.scale(velocity.dot(way))).length();
    }
}
