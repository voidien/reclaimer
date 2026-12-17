package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.ItemSleepReadout;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.space.ItemRest;
import com.voidreclaimer.space.ItemSleep;
import com.voidreclaimer.space.hold.HoldRule;
import com.voidreclaimer.space.hold.Holds;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@code debug itemsleep} ({@code debug/ItemSleepReadout}): each loose item counted by where it stands in its sleep. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ItemSleepReadoutGameTests {
    private ItemSleepReadoutGameTests() {}

    private static ItemEntity item(ServerLevel level, Vec3 at, Vec3 speed, Item kind) {
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(kind));
        item.setPickUpDelay(32_767);
        level.addFreshEntity(item);
        item.setDeltaMovement(speed);
        return item;
    }

    /**
     * Five items in their five states: a still one in open deep space reads "still inside the wait" and then "asleep"; one drifting off
     * reads moving, one held in a frame held, a nautilus shell (in the GameTest pack's {@code stays_awake}) kept awake by its tag, and a
     * weightless one still in the Overworld kept awake as not in zero-G. The counts over the five say the same.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void eachLooseItemIsCountedByWhereItStandsInItsSleep(GameTestHelper helper) {
        BlockPos pos = new BlockPos(703_000, 230, 16_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 8, () -> {
            ItemEntity still = item(space, Vec3.atCenterOf(pos), Vec3.ZERO, Items.COBBLESTONE);
            ItemEntity moving = item(space, Vec3.atCenterOf(pos.west(3)), new Vec3(-0.05, 0.0, 0.0), Items.COBBLESTONE);
            ItemEntity held = item(space, Vec3.atCenterOf(pos.north(3)), Vec3.ZERO, Items.COBBLESTONE);
            Holds.holdInWorld(held, Direction.UP, 0.0, HoldRule.axis(Direction.UP));
            ItemEntity shell = item(space, Vec3.atCenterOf(pos.south(3)), Vec3.ZERO, Items.NAUTILUS_SHELL);
            ItemEntity overworld = item(helper.getLevel(), helper.absoluteVec(new Vec3(1.5, 3.0, 1.5)), Vec3.ZERO, Items.COBBLESTONE);
            overworld.setNoGravity(true);
            List<ItemEntity> all = List.of(still, moving, held, shell, overworld);
            String[] early = {""};
            helper.startSequence().thenExecuteAfter(5, () -> early[0] = ItemSleepReadout.state(still)).thenWaitUntil(() -> {
                if (!ItemSleep.asleep(still) || still.tickCount < Config.ITEM_SLEEP_AFTER_TICKS.get() + 10) {
                    throw new GameTestAssertException("waiting for the still item to sleep");
                }
            }).thenExecute(() -> {
                // Every state is read once, here, before the held item is let go and the items are discarded: read after that, the
                // held one no longer reads held.
                String stillNow = ItemSleepReadout.state(still);
                String movingNow = ItemSleepReadout.state(moving);
                String heldNow = ItemSleepReadout.state(held);
                String shellNow = ItemSleepReadout.state(shell);
                String overworldNow = ItemSleepReadout.state(overworld);
                String facts = "still " + stillNow + " (at tick 5 " + early[0] + "), moving " + movingNow
                        + " (" + moving.getDeltaMovement().length() + " a tick, floor " + ItemRest.STILL_SPEED + "), held " + heldNow
                        + ", shell " + shellNow + ", overworld " + overworldNow;
                Map<String, Integer> counts = ItemSleepReadout.counts(all);
                boolean wasHeld = Holds.isHeld(held);
                Holds.release(held);
                all.forEach(ItemEntity::discard);
                VoidReclaimer.LOGGER.info("ITEMSLEEPREADOUT {} | {}", facts, counts);
                helper.assertTrue(wasHeld, "the held item was let go of its frame: the test shows nothing");
                helper.assertTrue(early[0].equals(ItemSleepReadout.WAITING) && stillNow.equals(ItemSleepReadout.ASLEEP),
                        "the still item does not read waiting and then asleep: " + facts);
                helper.assertTrue(movingNow.equals(ItemSleepReadout.MOVING) && heldNow.equals(ItemSleepReadout.HELD),
                        "the moving or the held item reads wrong: " + facts);
                helper.assertTrue(shellNow.equals(ItemSleep.KEPT_BY_TAG) && overworldNow.equals(ItemSleep.KEPT_NOT_ZERO_G),
                        "the shell or the Overworld item is not kept awake by its reason: " + facts);
                helper.assertTrue(counts.get(ItemSleepReadout.ASLEEP) == 1 && counts.get(ItemSleepReadout.MOVING) == 1 && counts.get(ItemSleepReadout.HELD) == 1
                        && counts.get(ItemSleep.KEPT_BY_TAG) == 1 && counts.get(ItemSleep.KEPT_NOT_ZERO_G) == 1 && counts.get(ItemSleepReadout.WAITING) == 0,
                        "the counts do not match the five items: " + counts + " | " + facts);
                helper.succeed();
            });
        });
    }
}
