package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * The held-body spike's pass/fail checks (2026-11-05): a body held in a ship's frame rests flush on a turned deck, Sable leaves it alone
 * and the frame carries it exactly while the deck spins and drifts, the server takes a held player's moves along a turned deck that it
 * would refuse a plain one, and nothing is held unless asked. The full sweep of angles and the cost are in {@code HeldFrameBench}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HeldFrameGameTests {
    private HeldFrameGameTests() {}

    /** Runs {@code each} once a tick for {@code ticks} ticks, then {@code done}: a new lambda every tick, as GameTestInfo needs. */
    private static void every(GameTestHelper helper, int ticks, IntConsumer each, Runnable done) {
        tick(helper, 0, ticks, each, done);
    }

    private static void tick(GameTestHelper helper, int at, int ticks, IntConsumer each, Runnable done) {
        if (at >= ticks) {
            done.run();
            return;
        }
        each.accept(at);
        helper.runAfterDelay(1, () -> tick(helper, at + 1, ticks, each, done));
    }

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    /** Pigs and armor stands dropped onto a deck at {@code degrees}, from low and high, rest on it flush and still, and never sink into it. */
    private static void restsFlush(GameTestHelper helper, int degrees, BlockPos pos) {
        ServerLevel space = space(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(degrees)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                List<Entity> bodies = new ArrayList<>();
                bodies.add(HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(-2, 2.5, -2)));
                bodies.add(HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(2, 6.0, -2)));
                bodies.add(HeldDecks.heldAt(space, deck, EntityType.ARMOR_STAND.create(space), deck.local(-2, 2.5, 2)));
                bodies.add(HeldDecks.heldAt(space, deck, EntityType.ARMOR_STAND.create(space), deck.local(2, 6.0, 2)));
                double[] lowest = {Double.MAX_VALUE};
                List<List<Double>> late = new ArrayList<>();
                bodies.forEach(body -> late.add(new ArrayList<>()));
                every(helper, 100, t -> {
                    for (int i = 0; i < bodies.size(); i++) {
                        double above = deck.above(bodies.get(i));
                        lowest[0] = Math.min(lowest[0], above);
                        if (t >= 60) {
                            late.get(i).add(above);
                        }
                    }
                }, () -> {
                    for (int i = 0; i < bodies.size(); i++) {
                        List<Double> rests = late.get(i);
                        double mean = rests.stream().mapToDouble(Double::doubleValue).average().orElse(Double.NaN);
                        double sd = Math.sqrt(rests.stream().mapToDouble(r -> (r - mean) * (r - mean)).average().orElse(Double.NaN));
                        Hold hold = Holds.of(bodies.get(i));
                        helper.assertTrue(hold != null && hold.grounded, "body " + i + " at " + degrees + "° is not standing on the deck");
                        helper.assertTrue(Math.abs(mean) <= 0.02, String.format(Locale.ROOT, "body %d at %d° rests %.4f off the deck", i, degrees, mean));
                        helper.assertTrue(sd < 0.005, String.format(Locale.ROOT, "body %d at %d° jitters by %.5f", i, degrees, sd));
                    }
                    helper.assertTrue(lowest[0] >= -0.05, String.format(Locale.ROOT, "a body went %.3f into the deck at %d°", lowest[0], degrees));
                    bodies.forEach(body -> {
                        Holds.release(body);
                        body.discard();
                    });
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_rest_45")
    public static void aHeldBodyRestsFlushOnADeckAtFortyFive(GameTestHelper helper) {
        restsFlush(helper, 45, new BlockPos(307_000, 230, 3_000));
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_rest_135")
    public static void aHeldBodyRestsFlushOnAnOverhangingDeck(GameTestHelper helper) {
        restsFlush(helper, 135, new BlockPos(307_200, 230, 3_000));
    }

    /**
     * A pig held on a turned deck that then spins about its up and drifts: Sable never tracks it or gives it a speed, nothing moves it but
     * the frame, and it stays on its spot on the deck to a hundredth of a block, standing the whole time.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "held_carry")
    public static void sableLeavesAHeldBodyAloneOnASpinningDeck(GameTestHelper helper) {
        BlockPos pos = new BlockPos(307_400, 230, 3_000);
        ServerLevel space = space(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(30)).rotateZ(Math.toRadians(40)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                var pig = HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(2.5, 1.0, 1.5));
                helper.runAfterDelay(40, () -> {
                    Hold hold = Holds.of(pig);
                    helper.assertTrue(hold != null && hold.grounded, "the pig did not settle on the deck");
                    Vec3 spot = hold.feet;
                    Quaterniond before = new Quaterniond(deck.ship().logicalPose().orientation());
                    HeldDecks.setMoving(deck, 0.15, new Vec3(1.0, 0.0, 0.5));
                    int[] airborne = {0};
                    every(helper, 100, t -> {
                        if (!hold.grounded) {
                            airborne[0]++;
                        }
                    }, () -> {
                        double turned = HeldDecks.turnedSince(deck, before);
                        double slip = hold.feet.distanceTo(spot);
                        String facts = String.format(Locale.ROOT, "turned %.1f°, slipped %.4f, off the deck %d ticks, tracked %d, inherited %d, drift after its tick %.2e, "
                                + "after the level %.3f, after the server %.3f", turned, slip, airborne[0], hold.trackedTicks, hold.inheritedTicks, hold.driftAfterTick,
                                hold.driftAfterLevel, hold.driftAfterServer);
                        VoidReclaimer.LOGGER.info("HOLD carry: {}", facts);
                        helper.assertTrue(turned > 5.0, "the deck did not spin: " + facts);
                        helper.assertTrue(hold.trackedTicks == 0 && hold.inheritedTicks == 0, "Sable claimed the held pig: " + facts);
                        helper.assertTrue(hold.driftAfterTick <= 1.0E-6, "something but the frame moved the pig in its tick: " + facts);
                        helper.assertTrue(slip <= 0.01 && airborne[0] == 0, "the pig did not stay on its spot: " + facts);
                        Holds.release(pig);
                        pig.discard();
                        deck.remove(space);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A held player's moves along a deck at 45°, sent as real move packets, are taken where they claim. A step into the deck is not a
     * place the frame's sweep can go: the frame keeps the feet on the deck, and the next tick puts the player back there.
     *
     * <p>The spike found the server takes a plain player's walk there too: vanilla re-checks a move only against world blocks, and a ship's
     * blocks are in its plot, far away; Sable also turns off "moved wrongly" near ships. So the frame, not the server's check, is what keeps
     * a held player out of the deck.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_moves")
    public static void aHeldPlayersMovesAreTakenAndTheFrameKeepsItOutOfTheDeck(GameTestHelper helper) {
        BlockPos pos = new BlockPos(307_600, 230, 3_000);
        ServerLevel space = space(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(45)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 start = deck.world(deck.local(-1.5, 0.0, -3.5));
                ServerPlayer held = TestPlayers.survivalInDeepSpace(helper, start.x, start.y, start.z);
                Holds.hold(held, deck.ship(), net.minecraft.core.Direction.UP, HeldDecks.PULL);
                int heldBack = walk(held, deck, -1.5);
                Vec3 last = deck.local(-1.5, 0.0, -3.5 + 40 * 0.175);
                double off = held.position().distanceTo(deck.world(last));
                Vec3 into = deck.world(last.add(0, -0.5, 0));
                TestPlayers.acceptTeleports(held);
                held.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(into.x, into.y, into.z, true));
                double feetAfterCheat = deck.above(held);

                Vec3 plainStart = deck.world(deck.local(1.5, 0.0, -3.5));
                ServerPlayer plain = TestPlayers.survivalInDeepSpace(helper, plainStart.x, plainStart.y, plainStart.z);
                int plainBack = walk(plain, deck, 1.5);
                helper.runAfterDelay(1, () -> {
                    double backOn = held.position().distanceTo(deck.world(last));
                    String facts = String.format(Locale.ROOT, "held pulled back %d of 40, %.4f from its last claim; after a step into the deck its feet are %.4f off it and a tick "
                            + "later it is %.4f from the deck's top; a plain player was pulled back %d of 40", heldBack, off, feetAfterCheat, backOn, plainBack);
                    VoidReclaimer.LOGGER.info("HOLD moves: {}", facts);
                    helper.assertTrue(heldBack == 0 && off <= 0.01, "the held player's walk was not taken: " + facts);
                    helper.assertTrue(Math.abs(feetAfterCheat) <= 0.01, "the frame let the feet into the deck: " + facts);
                    helper.assertTrue(backOn <= 0.01, "the frame did not put the player back on the deck: " + facts);
                    Holds.release(held);
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /** Sends forty moves along the deck at {@code x} across it, flush with its top; returns how many the server pulled back. */
    private static int walk(ServerPlayer player, HeldDecks.Deck deck, double x) {
        int back = 0;
        for (int i = 1; i <= 40; i++) {
            TestPlayers.acceptTeleports(player);
            Vec3 at = deck.world(deck.local(x, 0.0, -3.5 + i * 0.175));
            player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(at.x, at.y, at.z, true));
            if (TestPlayers.pulledBack(player)) {
                back++;
            }
        }
        TestPlayers.acceptTeleports(player);
        return back;
    }

    /** Nothing holds a body in play yet: a pig on a turned deck with nobody asking stays unheld, under Sable and vanilla as before. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_none")
    public static void nothingIsHeldUnlessAsked(GameTestHelper helper) {
        BlockPos pos = new BlockPos(307_800, 230, 3_000);
        ServerLevel space = space(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(45)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                var pig = EntityType.PIG.create(space);
                Vec3 at = deck.world(deck.local(0, 2.0, 0));
                pig.moveTo(at.x, at.y, at.z, 0f, 0f);
                space.addFreshEntity(pig);
                helper.runAfterDelay(40, () -> {
                    helper.assertTrue(Holds.of(pig) == null, "a pig nobody held is held");
                    pig.discard();
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }
}
