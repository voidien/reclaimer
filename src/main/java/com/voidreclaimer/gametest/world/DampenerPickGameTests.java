package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.ShipMotion;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.network.DampenerFrameVerdictPayload;
import com.voidreclaimer.network.PickDampenerFramePayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.flight.DampenerPick;
import com.voidreclaimer.flight.ShipFrame;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.ship.Aboard;
import java.util.Locale;
import java.util.UUID;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import net.minecraft.commands.arguments.EntityAnchorArgument;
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
 * The body's dampener frame key on the server ({@link DampenerPick}, docs/design/ui.md, "Dampener frame key"): the server takes the vessel
 * the client names only if it is there and within {@code flight.dampenerPickRange} (64) of the body, keeps a picked vessel to that reach
 * rather than {@code flight.shipFrameRange} (48), gives deep space's frame for none, and boarding picks the vessel by itself again.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DampenerPickGameTests {
    private DampenerPickGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theServerChecksThePickedFrameAndBoardingPicksAgain(GameTestHelper helper) {
        BlockPos pos = new BlockPos(965_000, 230, 4_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            // Sable finds a new ship's box in the world over its first ticks.
            helper.runAfterDelay(5, () -> check(helper, space, deck));
        });
    }

    private static void check(GameTestHelper helper, ServerLevel space, HeldDecks.Deck deck) {
        Vec3 nearAt = deck.world(deck.local(60.0, 1.0, 0.0));
        Vec3 farAt = deck.world(deck.local(80.0, 1.0, 0.0));
        Vec3 crewAt = deck.world(deck.local(12.0, 1.0, 0.0));
        ServerPlayer near = TestPlayers.survivalInDeepSpace(helper, nearAt.x, nearAt.y, nearAt.z);
        ServerPlayer far = TestPlayers.survivalInDeepSpace(helper, farAt.x, farAt.y, farAt.z);
        ServerPlayer crew = TestPlayers.survivalInDeepSpace(helper, crewAt.x, crewAt.y, crewAt.z);
        var sables = Aboard.trackedBy;
        boolean[] crewAboard = {true};
        try {
            // Sable's own word, set by the test: the crew is on the deck while crewAboard says so, nobody else ever.
            Aboard.trackedBy = who -> who == crew && crewAboard[0] ? deck.ship() : who == near || who == far || who == crew ? null : sables.apply(who);
            UUID vessel = deck.ship().getUniqueId();
            double nearOff = ShipFrame.distanceTo(deck.ship(), near.position());
            double farOff = ShipFrame.distanceTo(deck.ship(), far.position());
            String facts = String.format(Locale.ROOT, "near %.1f blocks off, far %.1f", nearOff, farOff);
            helper.assertTrue(nearOff > 48.0 && nearOff < 64.0 && farOff > 64.0, "the bodies are not where the test needs them: " + facts);

            ShipFrame.tick(near);
            helper.assertTrue(ShipFrame.ship(near) == null, "a vessel never boarded 56 blocks off was the frame by itself: " + ShipFrame.readout(near));
            helper.assertTrue(!DampenerPick.pick(near, UUID.randomUUID()), "a vessel that is not there was taken");
            // Through the key's payload: the server answers with its verdict, from which alone the client takes the frame.
            var farHeard = TestPlayers.record(far, DampenerFrameVerdictPayload.TYPE);
            PickDampenerFramePayload.rule(far, new PickDampenerFramePayload(java.util.Optional.of(vessel)));
            helper.assertTrue(farHeard.all(DampenerFrameVerdictPayload.class).equals(java.util.List.of(new DampenerFrameVerdictPayload(false, java.util.Optional.empty()))),
                    "a vessel past the key's reach was not refused to the client: heard " + farHeard + "; " + facts);
            ShipFrame.tick(far);
            helper.assertTrue(ShipFrame.ship(far) == null, "a refused pick changed the frame: " + ShipFrame.readout(far));

            var nearHeard = TestPlayers.record(near, DampenerFrameVerdictPayload.TYPE);
            PickDampenerFramePayload.rule(near, new PickDampenerFramePayload(java.util.Optional.of(vessel)));
            helper.assertTrue(nearHeard.all(DampenerFrameVerdictPayload.class).equals(java.util.List.of(new DampenerFrameVerdictPayload(true, java.util.Optional.of(vessel)))),
                    "a vessel within the key's reach was not taken for the client: heard " + nearHeard + "; " + facts);
            ShipFrame.tick(near);
            helper.assertTrue(ShipFrame.ship(near) == deck.ship(), "the picked vessel is not the frame past the frame's own range: " + ShipFrame.readout(near));
            helper.assertTrue(!DampenerPick.pick(near, UUID.randomUUID()), "a vessel that is not there was taken over a picked one");
            ShipFrame.tick(near);
            helper.assertTrue(ShipFrame.ship(near) == deck.ship(), "a refused pick let the picked frame go: " + ShipFrame.readout(near));
            near.setPos(far.position());
            ShipFrame.tick(near);
            helper.assertTrue(ShipFrame.ship(near) == null, "a picked vessel stayed the frame past the key's reach: " + ShipFrame.readout(near));

            ShipFrame.tick(crew);
            helper.assertTrue(ShipFrame.ship(crew) == deck.ship(), "boarding did not make the deck the frame: " + ShipFrame.readout(crew));
            // Sable's count sticks after a body leaves a deck (crewAboard stays true): aimed at nothing, the key wins over it, tick after tick.
            helper.assertTrue(DampenerPick.pick(crew, null), "deep space was refused");
            for (int i = 0; i < 3; i++) {
                ShipFrame.tick(crew);
                helper.assertTrue(ShipFrame.ship(crew) == null, "Sable's count from before the pick undid deep space, tick " + i + ": " + ShipFrame.readout(crew));
            }
            crewAboard[0] = false;
            ShipFrame.tick(crew);
            helper.assertTrue(ShipFrame.ship(crew) == null, "with Sable counting nothing, a frame came back: " + ShipFrame.readout(crew));
            crewAboard[0] = true;
            ShipFrame.tick(crew);
            helper.assertTrue(ShipFrame.ship(crew) == deck.ship(), "Sable counting the deck again after a gap did not board it: " + ShipFrame.readout(crew));
            // Picked with the key, then boarded for real (a gap in Sable's count and the count again), then left: boarding let the pick go.
            helper.assertTrue(DampenerPick.pick(crew, vessel), "the deck 12 blocks off was refused");
            ShipFrame.tick(crew);
            crewAboard[0] = false;
            ShipFrame.tick(crew);
            crewAboard[0] = true;
            ShipFrame.tick(crew);
            crewAboard[0] = false;
            crew.setPos(nearAt);
            ShipFrame.tick(crew);
            helper.assertTrue(ShipFrame.ship(crew) == null, "boarding did not let the pick go: the deck, now the ship last on, is still the frame 56 blocks off: "
                    + ShipFrame.readout(crew));
            helper.succeed();
        } finally {
            Aboard.trackedBy = sables;
            deck.remove(space);
            TestPlayers.remove(near);
            TestPlayers.remove(far);
            TestPlayers.remove(crew);
        }
    }

    /**
     * What the key aims at ({@link DampenerPick#aimed}): facing the deck from 56 blocks it is the deck, facing away it is nothing, and
     * from 76 blocks, past the key's reach, nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theKeyAimsAtTheDeckWithinReachOnly(GameTestHelper helper) {
        BlockPos pos = new BlockPos(966_000, 230, 4_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ServerPlayer near = levelWith(helper, deck, 60.0);
                ServerPlayer far = levelWith(helper, deck, 80.0);
                try {
                    Vec3 middle = middle(deck.ship().boundingBox());
                    near.lookAt(EntityAnchorArgument.Anchor.EYES, middle);
                    helper.assertTrue(DampenerPick.aimed(near) == deck.ship(), "facing the deck from 56 blocks, the key aims at "
                            + DampenerPick.aimed(near) + ", not the deck");
                    near.lookAt(EntityAnchorArgument.Anchor.EYES, near.getEyePosition().scale(2.0).subtract(middle));
                    helper.assertTrue(DampenerPick.aimed(near) == null, "facing away from the deck, the key aims at " + DampenerPick.aimed(near));
                    far.lookAt(EntityAnchorArgument.Anchor.EYES, middle);
                    helper.assertTrue(DampenerPick.aimed(far) == null, "facing the deck from 76 blocks, past the reach, the key aims at "
                            + DampenerPick.aimed(far));
                    helper.succeed();
                } finally {
                    deck.remove(space);
                    TestPlayers.remove(near);
                    TestPlayers.remove(far);
                }
            });
        });
    }

    /** Two decks along the look: the key aims at the nearer one. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theKeyAimsAtTheNearerOfTwoDecks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(967_000, 230, 4_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
            HeldDecks.Deck behind = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            HeldDecks.Deck before = HeldDecks.build(space, pos.east(28), 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = levelWith(helper, behind, 60.0);
                try {
                    player.lookAt(EntityAnchorArgument.Anchor.EYES, middle(behind.ship().boundingBox()));
                    helper.assertTrue(DampenerPick.aimed(player) == before.ship(), "with two decks along the look the key aims at "
                            + DampenerPick.aimed(player) + ", not the nearer " + before.ship());
                    helper.succeed();
                } finally {
                    behind.remove(space);
                    before.remove(space);
                    TestPlayers.remove(player);
                }
            });
        });
    }

    /**
     * A pick never changes the body's speed in the world on its tick (n1212c-q-dampener-pick-no-jump): a body at rest that picks a deck
     * going faster than its own top speed is brought toward the deck's speed by its brake's worth, not swung to it at once.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPickLeavesTheBodysSpeedForTheBrakeToChange(GameTestHelper helper) {
        BlockPos pos = new BlockPos(968_000, 230, 4_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            HeldDecks.setMoving(deck, 0.0, new Vec3(24.0, 0.0, 0.0));
            helper.runAfterDelay(15, () -> {
                Vec3 at = deck.world(deck.local(-20.0, 1.0, 0.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                var sables = Aboard.trackedBy;
                try {
                    Aboard.trackedBy = who -> who == player ? null : sables.apply(who);
                    player.setData(ModAttachments.ENERGY, new EnergyData(50f, player.getData(ModAttachments.ENERGY).capacity(), false));
                    ShipFrame.tick(player);
                    helper.assertTrue(DampenerPick.pick(player, deck.ship().getUniqueId()), "the deck 20 blocks off was refused");
                    ShipFrame.tick(player);
                    Vec3 real = ShipMotion.speedAt(space, deck.ship(), player.position());
                    double top = Handling.of(player).maxSpeed();
                    double brake = Handling.of(player).brakeDeceleration();
                    Vec3 next = ThrusterFlight.step(player, Vec3.ZERO, FlightInput.NONE);
                    String facts = String.format(Locale.ROOT, "the deck goes %s a tick, the body's top is %.3f and its brake %.4f; at rest, it went %s"
                            + " the tick after the pick; %s", real, top, brake, next, ShipFrame.readout(player));
                    helper.assertTrue(ShipFrame.ship(player) == deck.ship(), "the pick did not take: " + facts);
                    helper.assertTrue(real.length() > top + 2.0 * brake, "the deck is not fast enough for the test: " + facts);
                    helper.assertTrue(next.length() <= Math.max(brake, 0.005) + 1.0E-9, "the pick swung the body's speed in one tick: " + facts);
                    helper.succeed();
                } finally {
                    Aboard.trackedBy = sables;
                    deck.remove(space);
                    TestPlayers.remove(player);
                }
            });
        });
    }

    /** A test player {@code along} blocks off the deck's middle along x, its eyes level with the deck. */
    private static ServerPlayer levelWith(GameTestHelper helper, HeldDecks.Deck deck, double along) {
        Vec3 at = deck.world(deck.local(along, -0.5, 0.0));
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
        player.setPos(at.x, at.y - player.getEyeHeight(), at.z);
        return player;
    }

    private static Vec3 middle(BoundingBox3dc box) {
        return new Vec3((box.minX() + box.maxX()) / 2.0, (box.minY() + box.maxY()) / 2.0, (box.minZ() + box.maxZ()) / 2.0);
    }

    /**
     * The server drops a frame at the range's edge first, while its client still flies in it at the vessel's speed, and its speed check
     * carries that speed as a kept drift (carried-drift-grace). A pick of the vessel then settles from that drift, not from rest, so the
     * body going on at the vessel's speed is not pulled back.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "dampener_pick_flight")
    public static void aPickAfterTheServerDroppedTheFrameSettlesFromItsDrift(GameTestHelper helper) {
        BlockPos pos = new BlockPos(969_000, 230, 4_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            double top = topSpeed(helper, pos);
            HeldDecks.setMoving(deck, 0.0, new Vec3(0.0, -4.0 * top * 20.0, 0.0));
            helper.runAfterDelay(5, () -> {
                var box = deck.ship().boundingBox();
                Vec3 start = new Vec3(box.maxX() + Config.SHIP_FRAME_RANGE.get() - 1.0, (box.minY() + box.maxY()) / 2.0, (box.minZ() + box.maxZ()) / 2.0);
                ServerPlayer player = framedBody(helper, deck, start);
                Vec3 carry = ShipFrame.speed(player);
                int[] dropped = {-1};
                int[] picked = {-1};
                Vec3[] settled = {null};
                Runnable tidy = () -> {
                    Aboard.trackedBy = SABLE;
                    deck.remove(space);
                    TestPlayers.remove(player);
                };
                helper.assertTrue(ShipFrame.ship(player) == deck.ship(), "the deck did not become the frame");
                fly(helper, player, carry, 0, tick -> {
                    if (dropped[0] < 0 && ShipFrame.ship(player) == null) {
                        dropped[0] = tick;
                    }
                    if (dropped[0] >= 0 && tick == dropped[0] + 3) {
                        helper.assertTrue(DampenerPick.pick(player, deck.ship().getUniqueId()), "the deck just past the frame's range was refused");
                        picked[0] = tick;
                    }
                    if (picked[0] >= 0 && tick == picked[0] + 1) {
                        settled[0] = ShipFrame.speed(player);
                    }
                }, (tick, velocity) -> dropped[0] < 0 ? carry.add(top * 0.25, 0.0, 0.0) : carry,
                        tick -> picked[0] >= 0 && tick >= picked[0] + 30 || tick > 200, tidy, tick -> {
                            String facts = String.format(Locale.ROOT, "the deck goes %s a tick; the server dropped its frame at tick %d, the deck was picked at"
                                    + " tick %d and the frame went %s the tick after", carry, dropped[0], picked[0], settled[0]);
                            helper.assertTrue(picked[0] >= 0 && settled[0] != null, "the frame never dropped, or the deck was never picked: " + facts);
                            helper.assertTrue(settled[0].distanceTo(carry) < Math.max(Handling.of(player).brakeDeceleration(), 0.005) + 0.05,
                                    "the picked frame did not settle from the kept drift: " + facts);
                            return facts;
                        });
            });
        });
    }

    /**
     * Deep space picked from a fast vessel's frame settles from the vessel's speed at the brake rate, and the server's speed check counts the
     * settling frame as a frame (ShipFrame.framed): the body slowing as its dampener brakes is never pulled back.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "dampener_pick_flight")
    public static void aDeepSpacePickFromAFastFrameIsNotPulledBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(970_000, 230, 4_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            double top = topSpeed(helper, pos);
            HeldDecks.setMoving(deck, 0.0, new Vec3(0.0, -12.0 * top * 20.0, 0.0));
            helper.runAfterDelay(5, () -> {
                var box = deck.ship().boundingBox();
                Vec3 start = new Vec3(box.maxX() + 5.0, (box.minY() + box.maxY()) / 2.0, (box.minZ() + box.maxZ()) / 2.0);
                ServerPlayer player = framedBody(helper, deck, start);
                Vec3 carry = ShipFrame.speed(player);
                int pickAt = 22;
                Runnable tidy = () -> {
                    Aboard.trackedBy = SABLE;
                    deck.remove(space);
                    TestPlayers.remove(player);
                };
                helper.assertTrue(ShipFrame.ship(player) == deck.ship(), "the deck did not become the frame");
                fly(helper, player, carry, 0, tick -> {
                    if (tick == pickAt) {
                        helper.assertTrue(DampenerPick.pick(player, null), "deep space was refused");
                        HeldDecks.setMoving(deck, 0.0, deck.speed().scale(-1.0));
                    }
                }, (tick, velocity) -> tick < pickAt ? carry : ThrusterFlight.step(player, velocity, FlightInput.NONE),
                        tick -> tick >= pickAt + 120, tidy, tick -> {
                            var stats = player.getData(ModAttachments.FLIGHT_TRACKER).stats();
                            String facts = String.format(Locale.ROOT, "the deck went %s a tick (the body's top %.3f, brake %.4f); deep space picked at tick %d;"
                                    + " %d checks", carry, top, Handling.of(player).brakeDeceleration(), pickAt, stats.checks());
                            helper.assertTrue(carry.length() > 10.0 * top, "the deck is not fast enough for the test: " + facts);
                            helper.assertTrue(stats.checks() > 0, "the speed check never ran: " + facts);
                            return facts;
                        });
            });
        });
    }

    /** A dimension change ends a pick with the key and a frame still settling: the client starts in the new world with neither. */
    @GameTest(template = "empty")
    public static void aDimensionChangeEndsAPickAndItsSettling(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 971_000.5, 80.0, 0.5);
        try {
            DampenerPick.taken(player, UUID.randomUUID());
            helper.assertTrue(ShipFrame.framed(player) && ShipFrame.picked(player) != null, "the pick did not take: " + ShipFrame.readout(player));
            player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.CREATIVE);
            player.teleportTo(player.server.overworld(), 0.5, 120.0, 0.5, 0.0F, 0.0F);
            helper.assertTrue(player.level().dimension() == net.minecraft.world.level.Level.OVERWORLD, "the player did not reach the Overworld");
            helper.assertTrue(!ShipFrame.framed(player) && ShipFrame.picked(player) == null && ShipFrame.speed(player).lengthSqr() == 0.0,
                    "the pick or its settling outlived the dimension change: " + ShipFrame.readout(player));
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    private static final java.util.function.Function<net.minecraft.world.entity.player.Player, dev.ryanhcode.sable.sublevel.SubLevel> SABLE = Aboard.trackedBy;

    /** The test body's top speed, blocks a tick, read off a probe at {@code pos}. */
    private static double topSpeed(GameTestHelper helper, BlockPos pos) {
        ServerPlayer probe = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 40, pos.getZ() + 0.5);
        try {
            return Handling.of(probe).maxSpeed();
        } finally {
            TestPlayers.remove(probe);
        }
    }

    /**
     * A powered test body at {@code at}, in the deck's frame: Sable counts it on the deck for its first tick, as the play test's client
     * did, and on nothing after (the tests put {@link Aboard#trackedBy} back).
     */
    private static ServerPlayer framedBody(GameTestHelper helper, HeldDecks.Deck deck, Vec3 at) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
        player.setData(ModAttachments.ENERGY, new EnergyData(50f, player.getData(ModAttachments.ENERGY).capacity(), false));
        Aboard.trackedBy = who -> who == player ? deck.ship() : SABLE.apply(who);
        player.doTick();
        Aboard.trackedBy = who -> who == player ? null : SABLE.apply(who);
        return player;
    }

    private interface Move {
        Vec3 next(int tick, Vec3 velocity);
    }

    /**
     * Flies {@code player} a tick at a time as its client would: {@code before} runs first, the body moves by {@code move}'s velocity, and the
     * server ticks it, speed check and all. A pull back fails the test; at the first tick {@code finished} accepts, {@code verdict} checks
     * and the test passes. {@code tidy} runs either way.
     */
    private static void fly(GameTestHelper helper, ServerPlayer player, Vec3 velocity, int tick, java.util.function.IntConsumer before, Move move,
                            java.util.function.IntPredicate finished, Runnable tidy, java.util.function.IntFunction<String> verdict) {
        helper.runAfterDelay(1, () -> {
            Vec3 next;
            Vec3 going;
            try {
                before.accept(tick);
                going = move.next(tick, velocity);
                next = player.position().add(going);
                player.setPos(next.x, next.y, next.z);
                player.doTick();
            } catch (RuntimeException e) {
                tidy.run();
                throw e;
            }
            boolean pulled = player.position().distanceTo(next) > 1.0E-6;
            if (pulled || finished.test(tick)) {
                String facts;
                try {
                    facts = verdict.apply(tick);
                } finally {
                    tidy.run();
                }
                VoidReclaimer.LOGGER.info("DAMPENER pick flight: {}; {} at tick {}", facts, pulled ? "pulled back" : "never pulled back", tick);
                helper.assertTrue(!pulled, "the body was pulled back at tick " + tick + ": " + facts);
                helper.succeed();
                return;
            }
            fly(helper, player, going, tick + 1, before, move, finished, tidy, verdict);
        });
    }
}
