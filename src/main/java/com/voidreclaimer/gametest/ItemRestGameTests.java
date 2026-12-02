package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.space.ItemRest;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * Still loose items in deep space rest, moving one tick in four, as a still item on a floor does on a planet ({@code space/ItemRest},
 * row n1201d-perf-items-rest). An item moves on a tick when vanilla takes its drag off its speed (0.98 of it), so a speed under the
 * floor that shrinks on one tick of four is an item resting; position alone can't show it, since a move that slow sets none.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ItemRestGameTests {
    /** Ticks each test watches its items for. */
    private static final int WATCH = 40;
    /** A speed under the floor, in blocks a tick, along x. */
    private static final Vec3 CREEP = new Vec3(ItemRest.STILL_SPEED * 0.4, 0.0, 0.0);

    private ItemRestGameTests() {}

    private static ItemEntity item(ServerLevel level, Vec3 at, Vec3 speed) {
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(Items.COBBLESTONE));
        item.setPickUpDelay(32_767);
        level.addFreshEntity(item);
        item.setDeltaMovement(speed);
        return item;
    }

    /** Counts, over {@link #WATCH} ticks, the ticks on which {@code item}'s speed changed, then hands the count on. */
    private static void countMoves(GameTestHelper helper, ItemEntity item, java.util.function.IntConsumer then) {
        countMoves(helper, item, (moved, went) -> then.accept(moved));
    }

    /** As {@link #countMoves(GameTestHelper, ItemEntity, java.util.function.IntConsumer)}, handing on as well the ticks it changed place. */
    private static void countMoves(GameTestHelper helper, ItemEntity item, java.util.function.BiConsumer<Integer, Integer> then) {
        // The first read only notes where it starts: a sequence's first step runs in the tick it is made, before the item's next tick.
        Vec3[] last = {null, null};
        int[] moved = {0, 0};
        helper.startSequence().thenExecuteFor(WATCH + 1, () -> {
            Vec3 now = item.getDeltaMovement();
            if (last[0] != null && !now.equals(last[0])) {
                moved[0]++;
            }
            if (last[1] != null && !item.position().equals(last[1])) {
                moved[1]++;
            }
            last[0] = now;
            last[1] = item.position();
        }).thenExecute(() -> then.accept(moved[0], moved[1]));
    }

    /** A still item floating in open deep space moves one tick in four: its speed under the floor shrinks on 10 ticks of 40. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aStillItemInDeepSpaceMovesOneTickInFour(GameTestHelper helper) {
        BlockPos pos = new BlockPos(694_000, 230, 5_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 6, () -> {
            ItemEntity item = item(space, Vec3.atCenterOf(pos), CREEP);
            helper.runAfterDelay(2, () -> countMoves(helper, item, moved -> {
                item.discard();
                helper.assertTrue(moved == WATCH / ItemRest.EVERY, "a still item in deep space moved on " + moved + " ticks of " + WATCH + ", not "
                        + WATCH / ItemRest.EVERY);
                helper.succeed();
            }));
        });
    }

    /**
     * An item drifting faster than the floor moves every tick, its place and its speed, as before. It drifts straight up: zero-G has no
     * down, and only the floor stops an item going up or down from resting, since Sable already moves every item going across faster than
     * the floor ({@code ItemRest.STILL_SPEED}).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aMovingItemInDeepSpaceMovesEveryTick(GameTestHelper helper) {
        BlockPos pos = new BlockPos(695_000, 230, 5_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 6, () -> {
            ItemEntity item = item(space, Vec3.atCenterOf(pos).add(0.0, -3.0, 0.0), new Vec3(0.0, 0.01, 0.0));
            helper.runAfterDelay(2, () -> countMoves(helper, item, (Integer moved, Integer went) -> {
                item.discard();
                helper.assertTrue(moved == WATCH, "an item drifting up at 0.01 blocks a tick moved on " + moved + " ticks of " + WATCH);
                helper.assertTrue(went == WATCH, "an item drifting up at 0.01 blocks a tick changed place on " + went + " ticks of " + WATCH);
                helper.succeed();
            }));
        });
    }

    /** Outside deep space vanilla's rule is left as it was: an item with no gravity floating slower than the floor moves every tick. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aStillItemWithNoGravityOutsideDeepSpaceMovesEveryTick(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemEntity item = item(level, helper.absoluteVec(new Vec3(1.5, 3.0, 1.5)), CREEP);
        item.setNoGravity(true);
        item.setDeltaMovement(CREEP);
        helper.runAfterDelay(2, () -> countMoves(helper, item, moved -> {
            item.discard();
            helper.assertTrue(moved == WATCH, "an item with no gravity in " + level.dimension().location() + " moved on " + moved + " ticks of "
                    + WATCH);
            helper.succeed();
        }));
    }

    /**
     * A deck with a mast moving up at 2 blocks a second into two still items, not held by any field: one lying on its top, one floating
     * by the mast 2.5 blocks over it. Each tick the deck meets it, each rides on its top, never sinking into it or bouncing off, as before
     * the items rested: the ship's box keeps them moving every tick.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void stillItemsAboardADeckMovingUpRideIt(GameTestHelper helper) {
        aboardAMovingDeck(helper, new BlockPos(696_000, 230, 5_000), new Vec3(0.0, 2.0, 0.0));
    }

    /** The same deck moving up and sideways at once. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void stillItemsAboardADeckMovingUpAndAcrossRideIt(GameTestHelper helper) {
        aboardAMovingDeck(helper, new BlockPos(697_000, 230, 5_000), new Vec3(1.5, 2.0, 0.0));
    }

    private static void aboardAMovingDeck(GameTestHelper helper, BlockPos pos, Vec3 drift) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {
                for (int y = 0; y < 5; y++) {
                    level.setBlock(top.above(y), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
            });
            helper.runAfterDelay(5, () -> {
                ItemEntity onTop = item(space, deck.world(deck.local(2.5, 0.0, 2.5)), Vec3.ZERO);
                ItemEntity floating = item(space, deck.world(deck.local(-2.5, 2.5, -2.5)), Vec3.ZERO);
                helper.runAfterDelay(10, () -> {
                    HeldDecks.setMoving(deck, 0.0, drift);
                    List<String> lines = new ArrayList<>();
                    double[] lowest = {Double.MAX_VALUE, Double.MAX_VALUE};
                    double[] jump = {0.0, 0.0};
                    double[] last = {Double.NaN, Double.NaN};
                    // Where across the deck each was the first tick it lay on its top: once there, it goes where the deck goes.
                    Vec3[] boarded = {null, null};
                    int[] tick = {0};
                    helper.startSequence().thenExecuteFor(60, () -> {
                        tick[0]++;
                        ItemEntity[] both = {onTop, floating};
                        for (int i = 0; i < 2; i++) {
                            Vec3 local = deck.ship().logicalPose().transformPositionInverse(both[i].position()).subtract(deck.top());
                            lowest[i] = Math.min(lowest[i], local.y);
                            if (!Double.isNaN(last[i]) && last[i] < 0.05) {
                                // Riding: how far it moved off the deck's top in a tick.
                                jump[i] = Math.max(jump[i], Math.abs(local.y - last[i]));
                            }
                            if (boarded[i] == null && local.y < 0.05) {
                                boarded[i] = local;
                            }
                            last[i] = local.y;
                        }
                        lines.add("t" + tick[0] + " " + last[0] + " " + last[1]);
                    }).thenExecute(() -> {
                        Vec3 onTopAt = deck.ship().logicalPose().transformPositionInverse(onTop.position()).subtract(deck.top());
                        Vec3 floatingAt = deck.ship().logicalPose().transformPositionInverse(floating.position()).subtract(deck.top());
                        onTop.discard();
                        floating.discard();
                        deck.remove(space);
                        VoidReclaimer.LOGGER.info("ITEMREST {} onTop {} floating {} lowest {} {} jump {} {} | {}", drift, onTopAt, floatingAt,
                                lowest[0], lowest[1], jump[0], jump[1], String.join(", ", lines));
                        String[] names = {"the item on the deck", "the item by the mast"};
                        Vec3[] at = {onTopAt, floatingAt};
                        for (int i = 0; i < 2; i++) {
                            helper.assertTrue(Math.abs(at[i].y) < 0.05, names[i] + " ended " + at[i].y + " blocks off the deck's top moving " + drift);
                            helper.assertTrue(lowest[i] > -0.05, names[i] + " sank " + -lowest[i] + " blocks into the deck moving " + drift);
                            helper.assertTrue(jump[i] < 0.05, names[i] + " jumped " + jump[i] + " blocks off the deck in a tick moving " + drift);
                            helper.assertTrue(boarded[i] != null, names[i] + " never lay on the deck moving " + drift);
                            double slid = Math.hypot(at[i].x - boarded[i].x, at[i].z - boarded[i].z);
                            helper.assertTrue(slid < 0.2, names[i] + " slid " + slid + " blocks across the deck after it lay on it, moving " + drift);
                        }
                        helper.succeed();
                    });
                });
            });
        });
    }
}
