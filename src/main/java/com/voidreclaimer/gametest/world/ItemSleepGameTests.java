package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.space.ItemRest;
import com.voidreclaimer.space.ItemSleep;
import com.voidreclaimer.space.hold.HoldRule;
import com.voidreclaimer.space.hold.Holds;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * Loose items that sit still in zero-G sleep ({@code space/ItemSleep}, the owner's decision of 2026-12-16): still for
 * {@code itemSleepAfterTicks} (40) ticks, an item takes a full tick only once in {@code itemSleepWakeEvery} (20). An item moves on a
 * tick when vanilla takes its drag off its speed, so a speed under the floor that changes only on its full ticks is an item asleep.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ItemSleepGameTests {
    /** A speed under the floor, in blocks a tick, along x. */
    private static final Vec3 CREEP = new Vec3(ItemRest.STILL_SPEED * 0.4, 0.0, 0.0);
    /** The ship test's batch: a full tick only once in {@link #SLOW_WAKE}, so none comes while the deck comes at the item. */
    private static final String SHIP_BATCH = "item_sleep_ship";
    private static final int SLOW_WAKE = 200;

    private ItemSleepGameTests() {}

    @BeforeBatch(batch = SHIP_BATCH)
    public static void beforeShip(ServerLevel level) {
        Config.ITEM_SLEEP_WAKE_EVERY.set(SLOW_WAKE);
    }

    @AfterBatch(batch = SHIP_BATCH)
    public static void afterShip(ServerLevel level) {
        Config.ITEM_SLEEP_WAKE_EVERY.set(Config.ITEM_SLEEP_WAKE_EVERY.getDefault());
    }

    private static int after() {
        return Config.ITEM_SLEEP_AFTER_TICKS.get();
    }

    private static int every() {
        return Config.ITEM_SLEEP_WAKE_EVERY.get();
    }

    private static ItemEntity item(ServerLevel level, Vec3 at, Vec3 speed, Item kind) {
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(kind));
        item.setPickUpDelay(32_767);
        level.addFreshEntity(item);
        item.setDeltaMovement(speed);
        return item;
    }

    /** Whether {@code item}'s next tick is one of its full ones. */
    private static boolean nextIsFull(ItemEntity item) {
        return ItemSleep.fullTick(item.tickCount + 1, item.getId(), every());
    }

    /**
     * A still item in open deep space rests (moves one tick in four) for its first 40 ticks and then sleeps: from its 41st on it moves
     * only on its full ticks, one in 20. Each tick its speed changed on is checked against the tick it should have moved on.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aStillItemSleepsAfterTheWaitAndThenMovesOneTickInTwenty(GameTestHelper helper) {
        BlockPos pos = new BlockPos(703_000, 230, 5_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 6, () -> {
            ItemEntity item = item(space, Vec3.atCenterOf(pos), CREEP, Items.COBBLESTONE);
            int id = item.getId();
            Vec3[] last = {null};
            int[] lastTick = {-1};
            int[] checked = {0, 0, 0};
            List<String> wrong = new ArrayList<>();
            helper.startSequence().thenExecuteFor(after() + 81, () -> {
                int now = item.tickCount;
                Vec3 speed = item.getDeltaMovement();
                if (lastTick[0] >= 0 && now == lastTick[0] + 1) {
                    boolean moved = !speed.equals(last[0]);
                    boolean should = now <= after() ? ItemRest.movesAnyway(now, id) : ItemSleep.fullTick(now, id, every());
                    if (moved != should) {
                        wrong.add("tick " + now + (moved ? " moved" : " stood"));
                    }
                    checked[now <= after() ? 0 : 1]++;
                    // Never asleep within the wait; asleep from the tick after it, or the one after that when it was a full tick.
                    if (ItemSleep.asleep(item) ? now <= after() : now > after() + 1) {
                        wrong.add("tick " + now + (ItemSleep.asleep(item) ? " asleep" : " awake"));
                    }
                    checked[2] += moved && now > after() ? 1 : 0;
                }
                last[0] = speed;
                lastTick[0] = now;
            }).thenExecute(() -> {
                boolean asleep = ItemSleep.asleep(item);
                item.discard();
                helper.assertTrue(wrong.isEmpty(), "a still item (entity " + id + ") moved off its pattern, resting 1 in 4 to tick " + after()
                        + " and asleep 1 in " + every() + " after: " + String.join(", ", wrong));
                helper.assertTrue(checked[0] >= after() - 5 && checked[1] >= 70, "too few ticks read: " + checked[0] + " before the wait's end, "
                        + checked[1] + " after");
                helper.assertTrue(checked[2] >= 3 && asleep, "the item was not asleep at the end (" + asleep + ") or moved on " + checked[2]
                        + " ticks after the wait");
                helper.succeed();
            });
        });
    }

    /**
     * Two sleeping items side by side merge only on a full tick of one of them, and do merge on the first one: neither could merge (no
     * pickup) until both were asleep. A sleeping item's full tick looks for neighbours to merge with, where a still one's tick of 40 would.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void sleepingItemsMergeOnlyOnAFullTick(GameTestHelper helper) {
        BlockPos pos = new BlockPos(703_000, 230, 6_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 6, () -> {
            Vec3 at = Vec3.atCenterOf(pos);
            ItemEntity a = item(space, at, CREEP, Items.COBBLESTONE);
            ItemEntity b = item(space, at.add(0.4, 0.0, 0.0), CREEP, Items.COBBLESTONE);
            int[] freedAt = {-1};
            String[] merged = {null};
            helper.startSequence().thenWaitUntil(() -> {
                if (!ItemSleep.asleep(a) || !ItemSleep.asleep(b)) {
                    throw new GameTestAssertException("waiting for both items to sleep");
                }
            }).thenExecute(() -> {
                a.setPickUpDelay(0);
                b.setPickUpDelay(0);
                freedAt[0] = a.tickCount;
            }).thenExecuteFor(every() + 2, () -> {
                if (merged[0] == null && (a.isRemoved() || b.isRemoved())) {
                    ItemEntity gone = a.isRemoved() ? a : b;
                    ItemEntity kept = gone == a ? b : a;
                    boolean full = ItemSleep.fullTick(a.tickCount, a.getId(), every()) || ItemSleep.fullTick(b.tickCount, b.getId(), every());
                    merged[0] = String.format(Locale.ROOT, "tick %d, %d ticks after both could merge, a full tick of one: %s, kept %d", a.tickCount,
                            a.tickCount - freedAt[0], full, kept.getItem().getCount());
                    helper.assertTrue(full, "sleeping items merged on a light tick: " + merged[0]);
                    helper.assertTrue(kept.getItem().getCount() == 2, "the kept item holds " + kept.getItem().getCount() + ", not 2");
                }
            }).thenExecute(() -> {
                a.discard();
                b.discard();
                helper.assertTrue(merged[0] != null, "two sleeping items side by side never merged in " + (every() + 2) + " ticks");
                VoidReclaimer.LOGGER.info("ITEMSLEEP merged {}", merged[0]);
                helper.succeed();
            });
        });
    }

    /**
     * A sleeping item's age counts every tick, so it despawns on time, here at 100 ticks; and its pickup delay of 60 runs out on time,
     * though most of those ticks were light.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSleepingItemsAgeAndPickupDelayCountAndItDespawnsOnTime(GameTestHelper helper) {
        BlockPos pos = new BlockPos(703_000, 230, 7_000);
        int lifespan = 100;
        int delay = 60;
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 6, () -> {
            ItemEntity item = item(space, Vec3.atCenterOf(pos), CREEP, Items.COBBLESTONE);
            item.setPickUpDelay(delay);
            item.lifespan = lifespan;
            List<String> wrong = new ArrayList<>();
            int[] lastSeen = {-1};
            boolean[] slept = {false};
            helper.startSequence().thenWaitUntil(() -> {
                if (!item.isRemoved() && wrong.isEmpty()) {
                    int now = item.tickCount;
                    if (item.getAge() != now) {
                        wrong.add("age " + item.getAge() + " at tick " + now);
                    }
                    if (item.hasPickUpDelay() != now < delay) {
                        wrong.add("pickup delay " + (item.hasPickUpDelay() ? "left" : "gone") + " at tick " + now);
                    }
                    slept[0] |= ItemSleep.asleep(item);
                    lastSeen[0] = now;
                    throw new GameTestAssertException("waiting for the item to despawn");
                }
            }).thenExecute(() -> {
                item.discard();
                helper.assertTrue(wrong.isEmpty(), "a sleeping item's clocks fell behind: " + String.join(", ", wrong));
                helper.assertTrue(slept[0], "the item never slept");
                helper.assertTrue(lastSeen[0] == lifespan - 1, "the item was last seen at tick " + lastSeen[0] + " and despawned after it, not at "
                        + lifespan);
                helper.succeed();
            });
        });
    }

    /** A push wakes a sleeping item at once: on its next tick, a light one had it slept on, it moves and is awake. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPushWakesASleepingItemTheNextTick(GameTestHelper helper) {
        BlockPos pos = new BlockPos(703_000, 230, 8_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 6, () -> {
            ItemEntity item = item(space, Vec3.atCenterOf(pos), CREEP, Items.COBBLESTONE);
            Vec3[] from = {null};
            int[] pushedAt = {-1};
            String[] after = {null};
            helper.startSequence().thenExecuteFor(150, () -> {
                if (from[0] == null && ItemSleep.asleep(item) && !nextIsFull(item)) {
                    item.push(0.0, 0.05, 0.0);
                    from[0] = item.position();
                    pushedAt[0] = item.tickCount;
                } else if (from[0] != null && after[0] == null && item.tickCount == pushedAt[0] + 1) {
                    after[0] = String.format(Locale.ROOT, "moved %.4f, asleep %s", item.position().distanceTo(from[0]), ItemSleep.asleep(item));
                    helper.assertTrue(item.position().distanceTo(from[0]) > 0.04 && !ItemSleep.asleep(item),
                            "a pushed sleeping item did not wake on its next tick: " + after[0]);
                }
            }).thenExecute(() -> {
                item.discard();
                helper.assertTrue(after[0] != null, "the item was never pushed asleep, or its next tick was not read");
                helper.succeed();
            });
        });
    }

    /**
     * A deck coming up at 2 blocks a second at a sleeping item about 3 blocks over it wakes it before it reaches it, and the deck carries
     * it on its top, never passing into it. The item takes no full tick on the way ({@link #SLOW_WAKE}), so only the ships' pass
     * ({@code ItemSleep.wakeNearMovingShips}) can wake it; before the deck is near, it stays asleep.
     */
    @GameTest(template = "empty", timeoutTicks = 700, batch = SHIP_BATCH)
    public static void aDeckComingAtASleepingItemWakesItAndCarriesIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(703_000, 230, 9_000);
        Vec3 drift = new Vec3(0.0, 2.0, 0.0);
        double startAbove = 2.93;
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ItemEntity item = item(space, deck.world(deck.local(1.5, startAbove, 1.5)), CREEP, Items.COBBLESTONE);
                Vec3[] lastSpeed = {null};
                int[] far = {0, 0};
                double[] lowest = {Double.MAX_VALUE};
                double[] jump = {0.0};
                double[] last = {Double.NaN};
                Vec3[] boarded = {null};
                List<String> lines = new ArrayList<>();
                helper.startSequence().thenWaitUntil(() -> {
                    // Asleep, with its next full tick well past the deck's approach.
                    int toFull = Math.floorMod(-(item.tickCount + item.getId()), SLOW_WAKE);
                    if (!ItemSleep.asleep(item) || toFull < 100) {
                        throw new GameTestAssertException("waiting for the item to sleep with no full tick near");
                    }
                }).thenExecute(() -> {
                    lastSpeed[0] = item.getDeltaMovement();
                    HeldDecks.setMoving(deck, 0.0, drift);
                }).thenExecuteFor(60, () -> {
                    Vec3 local = deck.ship().logicalPose().transformPositionInverse(item.position()).subtract(deck.top());
                    Vec3 speed = item.getDeltaMovement();
                    if (Double.isNaN(last[0]) || last[0] > ItemRest.SHIP_MARGIN + 0.5) {
                        far[0]++;
                        if (!speed.equals(lastSpeed[0])) {
                            far[1]++;
                        }
                    }
                    lowest[0] = Math.min(lowest[0], local.y);
                    if (!Double.isNaN(last[0]) && last[0] < 0.05) {
                        jump[0] = Math.max(jump[0], Math.abs(local.y - last[0]));
                    }
                    if (boarded[0] == null && local.y < 0.05) {
                        boarded[0] = local;
                    }
                    last[0] = local.y;
                    lastSpeed[0] = speed;
                    lines.add(String.format(Locale.ROOT, "%.3f%s", local.y, ItemSleep.asleep(item) ? "z" : ""));
                }).thenExecute(() -> {
                    Vec3 at = deck.ship().logicalPose().transformPositionInverse(item.position()).subtract(deck.top());
                    item.discard();
                    deck.remove(space);
                    VoidReclaimer.LOGGER.info("ITEMSLEEP deck far {} of {} at {} lowest {} jump {} | {}", far[1], far[0], at, lowest[0], jump[0],
                            String.join(", ", lines));
                    helper.assertTrue(far[0] >= 5 && far[1] == 0, "the sleeping item moved on " + far[1] + " of the " + far[0]
                            + " ticks the deck was still far off");
                    helper.assertTrue(boarded[0] != null, "the item the deck came up to never lay on it; it ended " + at.y
                            + " blocks off the deck's top");
                    helper.assertTrue(lowest[0] > -0.05, "the item the deck came up to sank " + -lowest[0] + " blocks into it");
                    helper.assertTrue(Math.abs(at.y) < 0.05, "the item the deck came up to ended " + at.y + " blocks off the deck's top");
                    helper.assertTrue(jump[0] < 0.05, "the item the deck came up to jumped " + jump[0] + " blocks off it in a tick");
                    helper.succeed();
                });
            });
        });
    }

    /** A player picks up a sleeping item on a tick of its own, its pickup delay having run out on light ticks. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPlayerPicksUpASleepingItem(GameTestHelper helper) {
        BlockPos pos = new BlockPos(703_000, 230, 10_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 6, () -> {
            Vec3 at = Vec3.atCenterOf(pos);
            ItemEntity item = item(space, at, CREEP, Items.COBBLESTONE);
            item.setPickUpDelay(55);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x + 8.0, at.y, at.z);
            helper.startSequence().thenWaitUntil(() -> {
                if (item.tickCount < 60 || !ItemSleep.asleep(item) || nextIsFull(item)) {
                    throw new GameTestAssertException("waiting for the item to sleep past its pickup delay");
                }
            }).thenExecute(() -> {
                helper.assertFalse(item.hasPickUpDelay(), "a sleeping item's pickup delay of 55 was not over at tick " + item.tickCount);
                int before = player.getInventory().countItem(Items.COBBLESTONE);
                player.teleportTo(space, item.getX(), item.getY() - 0.5, item.getZ(), 0f, 0f);
                player.doTick();
                int took = player.getInventory().countItem(Items.COBBLESTONE) - before;
                boolean gone = item.isRemoved();
                item.discard();
                TestPlayers.remove(player);
                helper.assertTrue(gone && took == 1, "a player beside a sleeping item took " + took + " of it, the item " + (gone ? "gone" : "still there"));
                helper.succeed();
            });
        });
    }

    /** A hopper takes a sleeping item over it as soon as it may: it looks items up in its own tick. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHopperTakesASleepingItem(GameTestHelper helper) {
        BlockPos pos = new BlockPos(703_000, 230, 11_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 6, () -> {
            BlockPos power = pos.east();
            space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(power, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            space.setBlock(pos, Blocks.HOPPER.defaultBlockState(), 3);
            ItemEntity item = item(space, Vec3.atBottomCenterOf(pos).add(0.0, 1.3, 0.0), CREEP, Items.COBBLESTONE);
            item.setPickUpDelay(0);
            int[] freedAt = {-1};
            boolean[] asleepBefore = {false};
            helper.startSequence().thenWaitUntil(() -> {
                helper.assertTrue(!item.isRemoved(), "the powered hopper took the item at tick " + item.tickCount);
                if (!ItemSleep.asleep(item) || nextIsFull(item) || ItemSleep.fullTick(item.tickCount + 2, item.getId(), every())) {
                    throw new GameTestAssertException("waiting for the item to sleep");
                }
            }).thenExecute(() -> {
                freedAt[0] = item.tickCount;
                asleepBefore[0] = ItemSleep.asleep(item);
                space.setBlock(power, Blocks.AIR.defaultBlockState(), 3);
            }).thenWaitUntil(() -> {
                if (!(space.getBlockEntity(pos) instanceof HopperBlockEntity hopper) || hopper.countItem(Items.COBBLESTONE) != 1) {
                    throw new GameTestAssertException("waiting for the hopper to take the item");
                }
            }).thenExecute(() -> {
                int took = item.tickCount - freedAt[0];
                boolean gone = item.isRemoved();
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(asleepBefore[0] && gone && took <= 2, "the hopper took the item " + took + " ticks after it was let work, the item "
                        + (gone ? "gone" : "still there") + ", asleep before " + asleepBefore[0]);
                helper.succeed();
            });
        });
    }

    /**
     * A block a sleeping item lies in acts on it at once, though the item takes no move on its light ticks: a wooden pressure plate set
     * into its place is pressed within 2 ticks, never on the item's next full tick. Funnels, belts and portals take items the same way
     * ({@code entityInside}).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPressurePlateSetUnderASleepingItemIsPressedAtOnce(GameTestHelper helper) {
        BlockPos pos = new BlockPos(703_000, 230, 14_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 6, () -> {
            space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
            ItemEntity item = item(space, Vec3.atBottomCenterOf(pos).add(0.0, 0.05, 0.0), Vec3.ZERO, Items.COBBLESTONE);
            int[] setAt = {-1};
            helper.startSequence().thenWaitUntil(() -> {
                if (!ItemSleep.asleep(item) || nextIsFull(item) || ItemSleep.fullTick(item.tickCount + 2, item.getId(), every())) {
                    throw new GameTestAssertException("waiting for the item to sleep");
                }
            }).thenExecute(() -> {
                setAt[0] = item.tickCount;
                space.setBlock(pos, Blocks.OAK_PRESSURE_PLATE.defaultBlockState(), 3);
            }).thenWaitUntil(() -> {
                if (!space.getBlockState(pos).getValue(PressurePlateBlock.POWERED)) {
                    throw new GameTestAssertException("waiting for the plate to be pressed");
                }
            }).thenExecute(() -> {
                int took = item.tickCount - setAt[0];
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), 3);
                item.discard();
                helper.assertTrue(took <= 2, "the plate was pressed " + took + " ticks after it was set under the sleeping item (want 2 or fewer)");
                helper.succeed();
            });
        });
    }

    /** An item held in a frame ({@code space/hold}) never sleeps, though nothing moves it: its frame moves it. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anItemHeldInAFrameNeverSleeps(GameTestHelper helper) {
        BlockPos pos = new BlockPos(703_000, 230, 12_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 6, () -> {
            ItemEntity item = item(space, Vec3.atCenterOf(pos), Vec3.ZERO, Items.COBBLESTONE);
            Holds.holdInWorld(item, Direction.UP, 0.0, HoldRule.axis(Direction.UP));
            int[] asleep = {0, 0};
            helper.startSequence().thenExecuteFor(after() + 60, () -> {
                asleep[0] += ItemSleep.asleep(item) ? 1 : 0;
                asleep[1] = ItemSleep.clock(item).still();
            }).thenExecute(() -> {
                boolean held = Holds.isHeld(item);
                Holds.release(item);
                item.discard();
                helper.assertTrue(held, "the test's item was let go of its frame: the test shows nothing");
                helper.assertTrue(asleep[0] == 0, "an item held in a frame slept on " + asleep[0] + " ticks (still " + asleep[1] + ")");
                helper.succeed();
            });
        });
    }

    /** Where there is gravity (here the Overworld, the item weightless) an item never sleeps, and moves every tick as vanilla's rule says. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aStillItemWhereThereIsGravityNeverSleeps(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemEntity item = item(level, helper.absoluteVec(new Vec3(1.5, 3.0, 1.5)), CREEP, Items.COBBLESTONE);
        item.setNoGravity(true);
        item.setDeltaMovement(CREEP);
        int[] counts = {0, 0, 0};
        Vec3[] last = {null};
        helper.startSequence().thenExecuteFor(after() + 60, () -> {
            Vec3 speed = item.getDeltaMovement();
            if (last[0] != null) {
                counts[0]++;
                counts[1] += speed.equals(last[0]) ? 0 : 1;
            }
            counts[2] += ItemSleep.asleep(item) ? 1 : 0;
            last[0] = speed;
        }).thenExecute(() -> {
            item.discard();
            helper.assertTrue(counts[2] == 0, "an item in " + level.dimension().location() + " slept on " + counts[2] + " ticks");
            helper.assertTrue(counts[1] == counts[0], "an item in " + level.dimension().location() + " moved on " + counts[1] + " of "
                    + counts[0] + " ticks");
            helper.succeed();
        });
    }

    /**
     * An item in {@code #void_reclaimer:stays_awake} (the GameTest pack puts the nautilus shell in it) never sleeps; it still rests, one
     * move in four, as any still item in zero-G.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anItemInStaysAwakeNeverSleeps(GameTestHelper helper) {
        BlockPos pos = new BlockPos(703_000, 230, 13_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 6, () -> {
            ItemEntity item = item(space, Vec3.atCenterOf(pos), CREEP, Items.NAUTILUS_SHELL);
            int id = item.getId();
            int[] counts = {0, 0, 0};
            Vec3[] last = {null};
            int[] lastTick = {-1};
            helper.startSequence().thenExecuteFor(after() + 60, () -> {
                int now = item.tickCount;
                Vec3 speed = item.getDeltaMovement();
                if (lastTick[0] >= 0 && now == lastTick[0] + 1 && now > after()) {
                    counts[0]++;
                    counts[1] += speed.equals(last[0]) == ItemRest.movesAnyway(now, id) ? 1 : 0;
                }
                counts[2] += ItemSleep.asleep(item) ? 1 : 0;
                last[0] = speed;
                lastTick[0] = now;
            }).thenExecute(() -> {
                item.discard();
                helper.assertTrue(counts[2] == 0, "an item in #void_reclaimer:stays_awake slept on " + counts[2] + " ticks");
                helper.assertTrue(counts[0] >= 40 && counts[1] == 0, "an item in #void_reclaimer:stays_awake left the rest's one move in four on "
                        + counts[1] + " of " + counts[0] + " ticks past the wait");
                helper.succeed();
            });
        });
    }
}
