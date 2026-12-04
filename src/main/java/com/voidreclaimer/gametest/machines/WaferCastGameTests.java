package com.voidreclaimer.gametest.machines;

import com.simibubi.create.content.fluids.spout.SpoutBlockEntity;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.Rigs;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModFluids;
import com.voidreclaimer.registry.ModMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Rig {@code wafer_cast}: a real Create Spout two blocks over a Depot, with Liquid Silicon in it (the owner's answer of 2026-11-26 on
 * t1126b-cast-scene). The Ponder scene {@code wafer_cast} is built on this structure, so what it says is read from the game: an empty Depot
 * casts nothing and the Spout keeps its silicon; a Wafer Mould laid on it is cast into, 250 mB at a time, the mould stays on the Depot and one
 * Quartz Wafer comes out of it; the next cast waits until that wafer is taken. {@code MachineGameTests.spoutCastsAWaferOnlyIntoAMouldOnADepot}
 * calls the rule directly; this one lets Create's own Spout call it, as a player's does.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WaferCastGameTests {
    private WaferCastGameTests() {}

    private static int on(DepotBlockEntity depot, Item item) {
        var items = depot.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, depot.getBlockPos(), null);
        int count = 0;
        for (int slot = 0; slot < items.getSlots(); slot++) {
            if (items.getStackInSlot(slot).is(item)) {
                count += items.getStackInSlot(slot).getCount();
            }
        }
        return count;
    }

    private static int silicon(ServerLevel level, BlockPos spout) {
        var tank = level.getCapability(Capabilities.FluidHandler.BLOCK, spout, null);
        return tank == null ? -1 : tank.getFluidInTank(0).getAmount();
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aRealSpoutCastsAWaferIntoAMouldAndKeepsItsSiliconForAnEmptyDepot(GameTestHelper helper) {
        BlockPos area = new BlockPos(237_000, 80, 0);
        BlockPos depotAt = area.offset(2, 1, 2);
        BlockPos spoutAt = area.offset(2, 3, 2);
        TestAreas.inLoadedArea(helper, area, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Rigs.place(level, area, "wafer_cast");
            DepotBlockEntity depot = (DepotBlockEntity) level.getBlockEntity(depotAt);
            helper.assertTrue(level.getBlockEntity(spoutAt) instanceof SpoutBlockEntity, "no Spout in the rig: " + level.getBlockState(spoutAt));
            var tank = level.getCapability(Capabilities.FluidHandler.BLOCK, spoutAt, null);
            int amount = Config.CASTING_AMOUNT.get();
            int filled = tank.fill(new FluidStack(ModFluids.LIQUID_SILICON.source().get(), 2 * amount + 100), IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled > 0, "the Spout took no Liquid Silicon");
            int kept = silicon(level, spoutAt);
            var wafer = ModMaterials.QUARTZ_WAFER.get();
            var mould = ModMaterials.WAFER_MOULD.get();
            helper.startSequence()
                    // An empty Depot: the Spout holds its silicon and casts nothing.
                    .thenExecuteAfter(80, () -> {
                        helper.assertTrue(silicon(level, spoutAt) == kept, "the Spout let silicon go over an empty Depot: " + kept + " then " + silicon(level, spoutAt));
                        helper.assertTrue(on(depot, wafer) == 0 && depot.getHeldItem().isEmpty(), "an empty Depot got " + depot.getHeldItem() + " and " + on(depot, wafer) + " wafers");
                        depot.setHeldItem(new ItemStack(mould));
                    })
                    // A mould on it: one wafer comes out, the mould stays, the Spout paid one cast.
                    .thenWaitUntil(() -> helper.assertTrue(on(depot, wafer) == 1, "the Spout cast no wafer into the mould: depot holds " + depot.getHeldItem()
                            + ", " + on(depot, wafer) + " wafers, silicon " + silicon(level, spoutAt) + " of " + kept))
                    .thenExecute(() -> {
                        helper.assertTrue(depot.getHeldItem().is(mould) && on(depot, mould) == 1, "the mould did not stay: " + depot.getHeldItem());
                        helper.assertTrue(silicon(level, spoutAt) == kept - amount, "the cast should take " + amount + " mB: " + kept + " then " + silicon(level, spoutAt));
                    })
                    // The next cast waits for the wafer.
                    .thenExecuteAfter(120, () -> {
                        helper.assertTrue(on(depot, wafer) == 1 && silicon(level, spoutAt) == kept - amount,
                                "a second wafer was cast before the first was taken: " + on(depot, wafer) + " wafers, silicon " + silicon(level, spoutAt));
                        var items = level.getCapability(Capabilities.ItemHandler.BLOCK, depotAt, null);
                        for (int slot = 0; slot < items.getSlots(); slot++) {
                            if (items.getStackInSlot(slot).is(wafer)) {
                                items.extractItem(slot, 64, false);
                            }
                        }
                    })
                    .thenWaitUntil(() -> helper.assertTrue(on(depot, wafer) == 1 && silicon(level, spoutAt) == kept - 2 * amount,
                            "no second cast once the wafer was taken: " + on(depot, wafer) + " wafers, silicon " + silicon(level, spoutAt)))
                    .thenExecute(() -> {
                        depot.setHeldItem(ItemStack.EMPTY);
                        var items = level.getCapability(Capabilities.ItemHandler.BLOCK, depotAt, null);
                        for (int slot = 0; slot < items.getSlots(); slot++) {
                            items.extractItem(slot, 64, false);
                        }
                        level.setBlock(depotAt, Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(spoutAt, Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenSucceed();
        });
    }
}
