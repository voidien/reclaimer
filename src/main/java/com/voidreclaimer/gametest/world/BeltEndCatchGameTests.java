package com.voidreclaimer.gametest.world;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.logistics.funnel.BeltFunnelBlock;
import com.simibubi.create.content.logistics.funnel.FunnelBlock;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * What catches the items at a belt's end, read from the game (the replay of 2026-11-27, findings 78 and 81; row
 * {@code n1127a-belt-end-catch}). A first belt line in deep space loses everything it makes: off the end the items drift away. Three
 * shapes a builder tries, on a real Create belt turned by a motor: a chest past the end catches nothing; a funnel in the cell past the
 * end takes nothing and the item waits on the belt for good; a funnel over the belt's last block, on a chest one block up, fills the
 * chest. A teaching text about a belt's end rests on these, and a Create update that changes one fails here first.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BeltEndCatchGameTests {
    private BeltEndCatchGameTests() {}

    private static final int LENGTH = 4;

    private static BeltBlockEntity belt(ServerLevel level, BlockPos start) {
        return level.getBlockEntity(start) instanceof BeltBlockEntity belt ? belt.getControllerBE() : null;
    }

    private static int nuggets(ServerLevel level, BlockPos chest) {
        IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, chest, null);
        int count = 0;
        for (int slot = 0; items != null && slot < items.getSlots(); slot++) {
            if (items.getStackInSlot(slot).is(Items.IRON_NUGGET)) {
                count += items.getStackInSlot(slot).getCount();
            }
        }
        return count;
    }

    private static int onBelt(ServerLevel level, BlockPos start) {
        BeltBlockEntity belt = belt(level, start);
        return belt == null ? -1 : belt.getInventory().getTransportedItems().size();
    }

    private static void clear(ServerLevel level, BlockPos start) {
        // The belt first: a chest set to air under items would spill them.
        for (int pass = 0; pass < 2; pass++) {
            for (int x = -3; x <= LENGTH + 2; x++) {
                for (int y = 0; y <= 1; y++) {
                    for (int z = -1; z <= 0; z++) {
                        BlockPos at = start.offset(x, y, z);
                        if (level.getBlockEntity(at) instanceof net.minecraft.world.Container container) {
                            container.clearContent();
                        }
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
        }
        for (ItemEntity loose : level.getEntitiesOfClass(ItemEntity.class, new AABB(start).inflate(24))) {
            loose.discard();
        }
    }

    /**
     * A four-block belt along x at {@code start}, turned by a creative motor on its first shaft. Once it runs, {@code then} gets the
     * belt's last block (the one its items ride toward) and the direction past it, and a nugget is on the belt's middle.
     */
    private static void line(GameTestHelper helper, BlockPos start, BiConsumer<BlockPos, Direction> build, Runnable check) {
        TestAreas.inEntityTickingArea(helper, start.east(2), 10, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, start);
            var shaft = AllBlocks.SHAFT.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z);
            level.setBlock(start, shaft, 3);
            level.setBlock(start.east(LENGTH - 1), shaft, 3);
            BeltConnectorItem.createBelts(level, start, start.east(LENGTH - 1));
            level.setBlock(start.north(), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.SOUTH), 3);
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        BeltBlockEntity belt = belt(level, start);
                        helper.assertTrue(belt != null && belt.getDirectionAwareBeltMovementSpeed() != 0f,
                                "the belt does not run: " + level.getBlockState(start) + ", speed " + (belt == null ? "none" : String.valueOf(belt.getSpeed())));
                    })
                    .thenExecute(() -> {
                        boolean east = belt(level, start).getDirectionAwareBeltMovementSpeed() > 0f;
                        build.accept(east ? start.east(LENGTH - 1) : start, east ? Direction.EAST : Direction.WEST);
                        var item = new TransportedItemStack(new ItemStack(Items.IRON_NUGGET));
                        item.beltPosition = LENGTH / 2f;
                        item.prevBeltPosition = LENGTH / 2f;
                        belt(level, start).getInventory().addItem(item);
                    })
                    .thenIdle(5)
                    .thenExecute(() -> helper.assertTrue(onBelt(level, start) == 1, "the nugget did not go onto the belt: it carries " + onBelt(level, start)))
                    .thenWaitUntil(check)
                    .thenExecute(() -> clear(level, start))
                    .thenSucceed();
        });
    }

    /** A chest past a belt's end catches nothing: the item leaves the belt and hangs loose, the chest stays empty. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aChestPastABeltsEndCatchesNothing(GameTestHelper helper) {
        BlockPos start = new BlockPos(688_400, 80, 0);
        BlockPos[] chest = new BlockPos[1];
        ServerLevel level = TestPlayers.deepSpace(helper);
        line(helper, start, (end, out) -> {
            chest[0] = end.relative(out);
            level.setBlock(chest[0], Blocks.CHEST.defaultBlockState(), 3);
        }, () -> {
            helper.assertTrue(onBelt(level, start) == 0, "the nugget is still on the belt");
            int loose = level.getEntitiesOfClass(ItemEntity.class, new AABB(start).inflate(24), entity -> entity.getItem().is(Items.IRON_NUGGET)).size();
            helper.assertTrue(nuggets(level, chest[0]) == 0 && loose == 1,
                    "off the belt's end with a chest past it: " + nuggets(level, chest[0]) + " in the chest, " + loose + " loose (want 0 and 1)");
        });
    }

    /**
     * A funnel in the cell past a belt's end, mouth toward the belt and set to put in, takes nothing: after ten seconds the item still
     * waits at the belt's end and the chest behind the funnel is empty.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aFunnelPastABeltsEndTakesNothingAndTheItemWaits(GameTestHelper helper) {
        BlockPos start = new BlockPos(688_500, 80, 0);
        BlockPos[] chest = new BlockPos[1];
        int[] waited = {0};
        ServerLevel level = TestPlayers.deepSpace(helper);
        line(helper, start, (end, out) -> {
            chest[0] = end.relative(out, 2);
            level.setBlock(chest[0], Blocks.CHEST.defaultBlockState(), 3);
            level.setBlock(end.relative(out), AllBlocks.ANDESITE_FUNNEL.getDefaultState().setValue(FunnelBlock.FACING, out.getOpposite())
                    .setValue(FunnelBlock.EXTRACTING, false), 3);
        }, () -> {
            helper.assertTrue(nuggets(level, chest[0]) == 0 && onBelt(level, start) == 1,
                    "a funnel past the belt's end: " + nuggets(level, chest[0]) + " in the chest, " + onBelt(level, start) + " on the belt after "
                            + waited[0] + " ticks (want 0 and 1 for 200 ticks)");
            helper.assertTrue(++waited[0] >= 200, "waiting to see that the item stays: " + waited[0] + " of 200 ticks");
        });
    }

    /** A funnel over the belt's last block, mouth back along the belt, on a chest one block up past the end, fills the chest. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aFunnelOverABeltsLastBlockFillsTheChest(GameTestHelper helper) {
        BlockPos start = new BlockPos(688_600, 80, 0);
        BlockPos[] chest = new BlockPos[1];
        ServerLevel level = TestPlayers.deepSpace(helper);
        line(helper, start, (end, out) -> {
            chest[0] = end.relative(out).above();
            level.setBlock(chest[0], Blocks.CHEST.defaultBlockState(), 3);
            level.setBlock(end.above(), AllBlocks.ANDESITE_BELT_FUNNEL.getDefaultState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, out.getOpposite()).setValue(BeltFunnelBlock.SHAPE, BeltFunnelBlock.Shape.RETRACTED), 3);
        }, () -> helper.assertTrue(nuggets(level, chest[0]) == 1 && onBelt(level, start) == 0,
                "a funnel over the belt's last block: " + nuggets(level, chest[0]) + " in the chest, " + onBelt(level, start) + " on the belt (want 1 and 0)"));
    }

    /**
     * A Basin in the cell past a belt's end, on the belt's own level, takes what the belt carries (the replay of 2026-11-27: a line
     * that ends in a Basin for a Mixer needs no funnel).
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBasinPastABeltsEndTakesTheItem(GameTestHelper helper) {
        BlockPos start = new BlockPos(688_700, 80, 0);
        BlockPos[] basin = new BlockPos[1];
        ServerLevel level = TestPlayers.deepSpace(helper);
        line(helper, start, (end, out) -> {
            basin[0] = end.relative(out);
            level.setBlock(basin[0], AllBlocks.BASIN.getDefaultState(), 3);
        }, () -> {
            int loose = level.getEntitiesOfClass(ItemEntity.class, new AABB(start).inflate(24), entity -> entity.getItem().is(Items.IRON_NUGGET)).size();
            helper.assertTrue(nuggets(level, basin[0]) == 1 && onBelt(level, start) == 0,
                    "a Basin past the belt's end: " + nuggets(level, basin[0]) + " in the Basin, " + onBelt(level, start) + " on the belt, " + loose + " loose (want 1, 0)");
        });
    }
}
