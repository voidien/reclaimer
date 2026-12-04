package com.voidreclaimer.gametest.held;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * How a held body behaves at the edges (Phase 1.3 to 1.6): a fall along its frame's down hurts by the frame's pull, letting go of a body
 * standing on a turned deck lifts it clear rather than having vanilla and Sable kick it, a knock moves it along the deck, a held mob can't
 * jump the world's way, and riding lets it go.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HeldHandoffGameTests {
    private HeldHandoffGameTests() {}

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    /** On a wall (a deck at 90°), a pig falling ten blocks along the wall's down at full pull is hurt; one at a tenth of the pull is not. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_fall")
    public static void aHeldFallHurtsByItsFramesPull(GameTestHelper helper) {
        BlockPos pos = new BlockPos(312_400, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(90)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                LivingEntity full = HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(-2, 10.0, 0));
                LivingEntity weak = HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(2, 10.0, 0));
                Holds.of(weak).pull = HeldDecks.PULL * 0.1;
                helper.runAfterDelay(120, () -> {
                    String facts = String.format(Locale.ROOT, "full pull: health %.1f of %.1f, %.3f off the deck; a tenth: health %.1f, %.3f off the deck",
                            full.getHealth(), full.getMaxHealth(), deck.above(full), weak.getHealth(), deck.above(weak));
                    helper.assertTrue(Math.abs(deck.above(full)) <= 0.02 && Math.abs(deck.above(weak)) <= 0.02, "the pigs did not land: " + facts);
                    helper.assertTrue(full.getHealth() <= full.getMaxHealth() - 4.0f, "a ten-block fall at full pull did too little: " + facts);
                    helper.assertTrue(weak.getHealth() == weak.getMaxHealth(), "a ten-block fall at a tenth of the pull hurt: " + facts);
                    Holds.release(full);
                    Holds.release(weak);
                    full.discard();
                    weak.discard();
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * On the same wall, a held fall lands on the block under it as a fall under gravity does (Block.fallOn): ten blocks at full pull onto
     * the deck's iron hurts, onto a hay bale a fifth as much, onto slime not at all.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_fall")
    public static void aHeldFallLandsOnTheBlockUnderIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(312_400, 230, 6_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(90)), (level, top) -> {
                level.setBlock(top.offset(-2, 0, 0), net.minecraft.world.level.block.Blocks.HAY_BLOCK.defaultBlockState(), 3);
                level.setBlock(top.offset(2, 0, 0), net.minecraft.world.level.block.Blocks.SLIME_BLOCK.defaultBlockState(), 3);
            });
            helper.runAfterDelay(5, () -> {
                LivingEntity iron = HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(0, 11.0, 0));
                LivingEntity hay = HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(-2, 11.0, 0));
                LivingEntity slime = HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(2, 11.0, 0));
                helper.runAfterDelay(120, () -> {
                    float ironLost = iron.getMaxHealth() - iron.getHealth();
                    float hayLost = hay.getMaxHealth() - hay.getHealth();
                    float slimeLost = slime.getMaxHealth() - slime.getHealth();
                    String facts = String.format(Locale.ROOT, "lost on iron %.1f (%.3f off the deck), on hay %.1f (%.3f off its top), on slime %.1f (%.3f off its top)",
                            ironLost, deck.above(iron), hayLost, deck.above(hay) - 1.0, slimeLost, deck.above(slime) - 1.0);
                    helper.assertTrue(Math.abs(deck.above(iron)) <= 0.02 && Math.abs(deck.above(hay) - 1.0) <= 0.02 && Math.abs(deck.above(slime) - 1.0) <= 0.02,
                            "the pigs did not land: " + facts);
                    helper.assertTrue(ironLost >= 5.0f, "a ten-block fall at full pull onto iron did too little: " + facts);
                    helper.assertTrue(hayLost > 0.0f && hayLost <= 2.0f, "a ten-block fall onto hay was not softened to a fifth: " + facts);
                    helper.assertTrue(slimeLost == 0.0f, "a ten-block fall onto slime hurt: " + facts);
                    for (LivingEntity pig : new LivingEntity[] {iron, hay, slime}) {
                        Holds.release(pig);
                        pig.discard();
                    }
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /** A pig standing on a spinning deck at 30° is let go: it is lifted clear of the deck and goes on at the speed it had, not kicked. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_lift")
    public static void aStandingBodyLetGoIsLiftedClearNotKicked(GameTestHelper helper) {
        letGoOnASpinningDeck(helper, new BlockPos(312_600, 230, 3_000), 0.15);
    }

    /** The same on a deck turning twice as fast, 0.3 radians a second (L55: it was kicked 0.05 blocks a tick off its speed). */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_lift")
    public static void aStandingBodyLetGoOffAFasterDeckIsNotKicked(GameTestHelper helper) {
        letGoOnASpinningDeck(helper, new BlockPos(312_700, 230, 3_000), 0.3);
    }

    /** Ticks a let-go body is watched for a kick. */
    private static final int WATCHED = 10;
    /** The most a let-go body's step may change from one tick to the next: a pig's own wandering changes it by up to about 0.014 here, L55's kick was 0.05. */
    private static final double STEP_CHANGE = 0.03;

    private static void letGoOnASpinningDeck(GameTestHelper helper, BlockPos pos, double spin) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(30)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Entity pig = HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(2, 0.5, 0));
                helper.runAfterDelay(20, () -> {
                    HeldDecks.setMoving(deck, spin, new Vec3(0.5, 0, 0));
                    helper.runAfterDelay(20, () -> {
                        Vec3 speed = Holds.of(pig).worldSpeed();
                        Vec3 before = pig.position();
                        Holds.release(pig);
                        double lifted = pig.position().distanceTo(before);
                        Vec3[] last = {pig.position()};
                        Vec3[] first = {Vec3.ZERO};
                        Vec3[] before2 = {Vec3.ZERO};
                        double[] worst = {0};
                        int[] seen = {0};
                        // Ten ticks after letting go: the first step as fast as the deck carried it, and each after it close to the one before.
                        // Drag and a pig's own wandering change it a little each tick; a kick, or the turning deck meeting it again, jumps.
                        // The first call is this same tick, before the pig has moved.
                        tick(helper, 0, WATCHED + 1, () -> {
                            Vec3 step = pig.position().subtract(last[0]);
                            last[0] = pig.position();
                            if (seen[0]++ == 0) {
                                return;
                            }
                            if (seen[0] == 2) {
                                first[0] = step;
                            } else {
                                worst[0] = Math.max(worst[0], step.subtract(before2[0]).length());
                            }
                            before2[0] = step;
                        }, () -> {
                            Vec3 went = first[0];
                            // Up and standing say whether the deck met it again: in the one order this failed in, it went on as fast sideways and was stepped up 0.084.
                            String facts = String.format(Locale.ROOT, "lifted %.3f, speed %.4f, went %.4f, %.4f off (%.4f of it up, standing %s), worst change of a step over %d ticks %.4f",
                                    lifted, speed.length(), went.length(), went.subtract(speed).length(), went.y - speed.y, pig.onGround(), WATCHED, worst[0]);
                            VoidReclaimer.LOGGER.info("HOLD lift: {}", facts);
                            // The first 0.02 step that clears is 0.24 here and leaves the box 0.015 from the deck: Holds.LIFT_GAP (0.1) goes on top.
                            helper.assertTrue(lifted >= 0.3 && lifted <= 0.5, "it was not lifted clear with a gap to the deck, or lifted too far: " + facts);
                            helper.assertTrue(went.subtract(speed).length() <= 0.02, "it was kicked on letting go: " + facts);
                            helper.assertTrue(worst[0] <= STEP_CHANGE, "it was kicked after letting go, or met the deck again: " + facts);
                            pig.discard();
                            deck.remove(space);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /** A knock along a wall moves a held pig along it, which then grips again; a pig trying to jump stays where it stands. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_knock")
    public static void aKnockSlidesAHeldBodyAndAJumpDoesNothing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(312_800, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(90)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Entity knocked = HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(-2, 0.5, -2));
                Mob jumper = HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(2, 0.5, 0));
                helper.runAfterDelay(20, () -> {
                    Vec3 from = Holds.of(knocked).feet;
                    Vec3 jumperFrom = Holds.of(jumper).feet;
                    Vec3 along = deck.ship().logicalPose().transformNormal(new Vec3(0, 0, 1));
                    knocked.setDeltaMovement(knocked.getDeltaMovement().add(along.scale(0.6)));
                    double[] moved = {0};
                    tick(helper, 0, 30, () -> {
                        // A mob's jump control sets its jump each tick; a vanilla jump is along the world's up, which on this wall runs along it.
                        jumper.getJumpControl().jump();
                        moved[0] = Math.max(moved[0], Holds.of(jumper).feet.distanceTo(jumperFrom));
                    }, () -> {
                        Hold hold = Holds.of(knocked);
                        double slid = hold.feet.z - from.z;
                        String facts = String.format(Locale.ROOT, "slid %.3f along the wall, standing %s, %.4f off it; the jumper moved %.4f", slid, hold.grounded, deck.above(knocked), moved[0]);
                        helper.assertTrue(slid > 0.5 && hold.grounded && Math.abs(deck.above(knocked)) <= 0.02, "the knock did not slide it along the wall: " + facts);
                        helper.assertTrue(moved[0] <= 0.02, "a held pig jumped: " + facts);
                        Holds.release(knocked);
                        Holds.release(jumper);
                        knocked.discard();
                        jumper.discard();
                        deck.remove(space);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** A pig moving when a frame takes it keeps that speed in the frame, once: the speed it had is not counted again as a knock. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_enter")
    public static void aBodyTakenIntoAFrameKeepsItsSpeedOnce(GameTestHelper helper) {
        BlockPos pos = new BlockPos(313_200, 260, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            // An unturned deck: its coordinates run as the world's.
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Mob pig = EntityType.PIG.create(space);
                pig.setDeltaMovement(0.3, 0.0, 0.0);
                pig = HeldDecks.heldAt(space, deck, pig, deck.local(-3.0, 3.0, 0.0));
                double from = Holds.of(pig).feet.x;
                Mob moving = pig;
                helper.runAfterDelay(1, () -> {
                    double went = Holds.of(moving).feet.x - from;
                    helper.assertTrue(Math.abs(went - 0.3) <= 0.01, String.format(Locale.ROOT, "it went %.4f in its first tick, having 0.3", went));
                    Holds.release(moving);
                    moving.discard();
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    private static void tick(GameTestHelper helper, int at, int ticks, Runnable each, Runnable done) {
        if (at >= ticks) {
            done.run();
            return;
        }
        each.run();
        helper.runAfterDelay(1, () -> tick(helper, at + 1, ticks, each, done));
    }

    /** With the hold rule on, a pig held by a deck's field that starts riding a minecart is let go. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_ride")
    public static void aHeldPigThatRidesIsLetGo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(313_000, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(45)),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(-3, 0, -3), 8));
            helper.runAfterDelay(5, () -> {
                Mob pig = EntityType.PIG.create(space);
                Vec3 at = deck.world(deck.local(1.5, 1.0, 1.5));
                pig.moveTo(at.x, at.y, at.z, 0f, 0f);
                pig.goalSelector.removeAllGoals(goal -> true);
                space.addFreshEntity(pig);
                helper.runAfterDelay(30, () -> {
                    helper.assertTrue(Holds.isHeld(pig), "the deck's field did not hold the pig");
                    var cart = EntityType.MINECART.create(space);
                    cart.moveTo(pig.getX(), pig.getY(), pig.getZ(), 0f, 0f);
                    space.addFreshEntity(cart);
                    pig.startRiding(cart, true);
                    helper.runAfterDelay(3, () -> {
                        helper.assertTrue(!Holds.isHeld(pig), "a riding pig is still held");
                        Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                        pig.discard();
                        cart.discard();
                        deck.remove(space);
                        helper.succeed();
                    });
                });
            });
        });
    }
}
