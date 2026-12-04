package com.voidreclaimer.gametest.held;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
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
import net.minecraft.server.level.ServerLevel;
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

    /**
     * A test deck clears as far past its edge as it is asked (n1117f-heldecks-clear-height): by default {@code HeldDecks.CLEAR} blocks past
     * its half-width each way and up, and with a distance given, that far: a block at the edge of what is asked is gone, and the one just
     * past it is left.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "held_clear")
    public static void aTestDeckClearsAsFarAsItIsAskedTo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(552_000, 230, 0);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
            int half = 1;
            // The edge of what is cleared and the block past it, up, down and out to the side, for the default and for a given distance.
            int[] clears = {HeldDecks.CLEAR, 12};
            for (int clear : clears) {
                int reach = half + clear;
                List<BlockPos> inside = List.of(pos.offset(0, reach, 0), pos.offset(0, -reach, 0), pos.offset(reach, 0, 0), pos.offset(0, 0, -reach));
                List<BlockPos> past = List.of(pos.offset(0, reach + 1, 0), pos.offset(0, -reach - 1, 0), pos.offset(reach + 1, 0, 0), pos.offset(0, 0, -reach - 1));
                inside.forEach(at -> space.setBlock(at, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2));
                past.forEach(at -> space.setBlock(at, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2));
                HeldDecks.Deck deck = clear == HeldDecks.CLEAR
                        ? HeldDecks.build(space, pos, half, new Quaterniond(), (level, top) -> {})
                        : HeldDecks.build(space, pos, half, clear, new Quaterniond(), (level, top) -> {});
                List<BlockPos> notCleared = inside.stream().filter(at -> !space.getBlockState(at).isAir()).toList();
                List<BlockPos> cleared = past.stream().filter(at -> space.getBlockState(at).isAir()).toList();
                deck.remove(space);
                past.forEach(at -> space.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2));
                helper.assertTrue(notCleared.isEmpty(), "with " + clear + " to clear, blocks at its edge were left: " + notCleared);
                helper.assertTrue(cleared.isEmpty(), "with " + clear + " to clear, blocks past its edge were cleared too: " + cleared);
            }
            helper.succeed();
        });
    }

    /** Pigs and armor stands dropped onto a deck at {@code degrees}, from low and high, rest on it flush and still, and never sink into it. */
    private static void restsFlush(GameTestHelper helper, int degrees, BlockPos pos) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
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
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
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
     * A pig held on a turned deck that then spins about its up turns with the deck ({@link Holds#turnWithFrame}): its yaw, body and head
     * go round by as much as the deck, so it keeps facing the same way on it. Before, a held mob kept its world yaw and the deck turned
     * under it (Held bodies 2.6, 2026-11-08). Its goals are gone ({@code HeldDecks.heldAt}), so nothing else turns it.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "held_mob_turn")
    public static void aHeldPigTurnsWithItsSpinningDeck(GameTestHelper helper) {
        BlockPos pos = new BlockPos(307_600, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(30)).rotateZ(Math.toRadians(40)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                var pig = HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(2.5, 1.0, 1.5));
                helper.runAfterDelay(40, () -> {
                    Hold hold = Holds.of(pig);
                    helper.assertTrue(hold != null && hold.grounded, "the pig did not settle on the deck");
                    float yaw = pig.getYRot();
                    float body = pig.yBodyRot;
                    float head = pig.getYHeadRot();
                    Quaterniond before = new Quaterniond(deck.ship().logicalPose().orientation());
                    HeldDecks.setMoving(deck, 0.15, Vec3.ZERO);
                    helper.runAfterDelay(100, () -> {
                        double turned = HeldDecks.turnedSince(deck, before);
                        double yawTurned = pig.getYRot() - yaw;
                        double bodyTurned = pig.yBodyRot - body;
                        double headTurned = pig.getYHeadRot() - head;
                        boolean held = Holds.of(pig) == hold;
                        String facts = String.format(Locale.ROOT, "the deck turned %.1f°, the pig's yaw %.1f°, body %.1f°, head %.1f°, still held %s",
                                turned, yawTurned, bodyTurned, headTurned, held);
                        VoidReclaimer.LOGGER.info("HOLD mob turn: {}", facts);
                        Holds.release(pig);
                        pig.discard();
                        deck.remove(space);
                        helper.assertTrue(turned > 20.0 && held, "the deck did not spin with the pig on it: " + facts);
                        // The deck spins right-handed about its up, which points above the horizon: seen from above that is anticlockwise,
                        // and vanilla's yaw falls that way round.
                        helper.assertTrue(Math.abs(yawTurned + turned) < 2.0, "the pig did not turn with its deck: " + facts);
                        helper.assertTrue(Math.abs(bodyTurned - yawTurned) < 2.0 && Math.abs(headTurned - yawTurned) < 2.0,
                                "the pig's body or head did not turn with its yaw: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** Nothing holds a body in play yet: a pig on a turned deck with nobody asking stays unheld, under Sable and vanilla as before. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_none")
    public static void nothingIsHeldUnlessAsked(GameTestHelper helper) {
        BlockPos pos = new BlockPos(307_800, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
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
