package com.voidreclaimer.gametest.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The ferry carries fluid too (the owner's answers of 2026-12-21, rows n1221d-ferry-fluid-*): {@code helper.fluidCarry} (5,000 mB) a trip,
 * items first and then fluid, one kind a trip, never fluid a loaded destination refuses; fluid aboard is saved and goes on the drone's item.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HelperFluidFerryGameTests {
    private static final int Y = 80;

    private HelperFluidFerryGameTests() {}

    private static void removeDrones(ServerLevel level, BlockPos around) {
        level.getEntitiesOfClass(HelperDrone.class, new AABB(around).inflate(40)).forEach(HelperDrone::discard);
        level.getEntitiesOfClass(ItemEntity.class, new AABB(around).inflate(40)).forEach(ItemEntity::discard);
    }

    private static IFluidHandler fluids(ServerLevel level, BlockPos pos) {
        return level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
    }

    private static int water(ServerLevel level, BlockPos pos) {
        IFluidHandler handler = fluids(level, pos);
        int total = 0;
        for (int tank = 0; handler != null && tank < handler.getTanks(); tank++) {
            FluidStack held = handler.getFluidInTank(tank);
            if (held.is(Fluids.WATER)) {
                total += held.getAmount();
            }
        }
        return total;
    }

    private static int stones(ServerLevel level, BlockPos pos) {
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        int total = 0;
        for (int slot = 0; handler != null && slot < handler.getSlots(); slot++) {
            if (handler.getStackInSlot(slot).is(Items.STONE)) {
                total += handler.getStackInSlot(slot).getCount();
            }
        }
        return total;
    }

    private static void fresh(ServerLevel level, BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, state, 3);
    }

    /** 7,000 mB of water goes over in two trips, 5,000 and then 2,000, and the drone ends with none aboard. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aDroneFerriesFluidBetweenTwoTanksInTripsOfItsCarry(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_579_000, Y, 0);
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            removeDrones(level, pos);
            BlockPos a = pos, b = pos.east(6);
            fresh(level, a, com.simibubi.create.AllBlocks.FLUID_TANK.getDefaultState());
            fresh(level, b, com.simibubi.create.AllBlocks.FLUID_TANK.getDefaultState());
            helper.startSequence()
                    .thenExecuteAfter(2, () -> {
                        helper.assertTrue(fluids(level, a).fill(new FluidStack(Fluids.WATER, 7_000), IFluidHandler.FluidAction.EXECUTE) == 7_000,
                                "the source tank took less than 7,000 mB");
                        HelperDrone.spawn(level, Vec3.atCenterOf(pos.east(3)).add(0, 2, 0), HelperLinks.EMPTY.withSource(a).withDestination(b), null);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(level.getEntitiesOfClass(HelperDrone.class, new AABB(pos).inflate(20)).stream()
                            .anyMatch(drone -> drone.fluid().getAmount() == Config.HELPER_FLUID_CARRY.get()), "no drone carries a whole trip of fluid"))
                    .thenWaitUntil(() -> helper.assertTrue(water(level, b) == 7_000, "the destination holds " + water(level, b) + " mB"))
                    .thenExecute(() -> {
                        try {
                            helper.assertTrue(water(level, a) == 0, "the source kept " + water(level, a) + " mB");
                            HelperDrone drone = level.getEntitiesOfClass(HelperDrone.class, new AABB(pos).inflate(20)).get(0);
                            helper.assertTrue(drone.fluid().isEmpty(), "the drone kept " + drone.fluid().getAmount() + " mB");
                        } finally {
                            removeDrones(level, pos);
                            level.setBlock(a, Blocks.AIR.defaultBlockState(), 3);
                            level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
                        }
                    })
                    .thenSucceed();
        });
    }

    /**
     * A Basin holding stones and water: the stones go first, one kind a trip, and the water stays, as the destination is a chest, which
     * takes no fluid.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void itemsGoFirstAndNoFluidIsTakenForAChest(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_580_000, Y, 0);
        // Watched from the test's top level: an onEachTick inside the area's scheduled body rehashes the map GameTestInfo is walking.
        HelperDrone[] watched = {null};
        boolean[] both = {false};
        helper.onEachTick(() -> both[0] |= watched[0] != null && !watched[0].carried().isEmpty() && !watched[0].fluid().isEmpty());
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            removeDrones(level, pos);
            BlockPos a = pos, b = pos.east(6);
            fresh(level, a, com.simibubi.create.AllBlocks.BASIN.getDefaultState());
            fresh(level, b, Blocks.CHEST.defaultBlockState());
            IItemHandler basinItems = level.getCapability(Capabilities.ItemHandler.BLOCK, a, null);
            helper.assertTrue(basinItems.insertItem(0, new ItemStack(Items.STONE, 4), false).isEmpty(), "the basin took no stones");
            helper.assertTrue(fluids(level, a).fill(new FluidStack(Fluids.WATER, 1_000), IFluidHandler.FluidAction.EXECUTE) == 1_000, "the basin took no water");
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos.east(3)).add(0, 2, 0), HelperLinks.EMPTY.withSource(a).withDestination(b), null);
            watched[0] = drone;
            // 6 blocks each way at 0.35 blocks a tick: the stones' trip and a second look at the basin take well under 250 ticks.
            helper.startSequence().thenExecuteAfter(250, () -> {
                try {
                    helper.assertTrue(stones(level, b) == 4, "the chest holds " + stones(level, b) + " stones");
                    helper.assertTrue(water(level, a) == 1_000, "the drone took " + (1_000 - water(level, a)) + " mB for a chest");
                    helper.assertTrue(!both[0], "the drone carried items and fluid on one trip");
                    helper.assertTrue(drone.fluid().isEmpty() && drone.carried().isEmpty(), "the drone carries " + drone.carried() + " and "
                            + drone.fluid().getAmount() + " mB");
                } finally {
                    removeDrones(level, pos);
                    level.setBlock(a, Blocks.AIR.defaultBlockState(), 3);
                    level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
                }
            }).thenSucceed();
        });
    }

    /** Fluid aboard is saved, goes on the drone's item and comes back with it; a fluid no mod knows is kept as saved, and none unloads. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void fluidAboardIsSavedAndCarriedOnItsItemAndOneThatCannotBeReadIsKept(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_581_000, Y, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            removeDrones(level, pos);
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos).add(0, 2, 0), HelperLinks.EMPTY, null);
            var player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 4, pos.getZ() + 0.5);
            try {
                drone.setFluid(new FluidStack(Fluids.WATER, 1_234));
                CompoundTag saved = drone.saveWithoutId(new CompoundTag());
                drone.setFluid(FluidStack.EMPTY);
                drone.load(saved);
                helper.assertTrue(drone.fluid().is(Fluids.WATER) && drone.fluid().getAmount() == 1_234, "saved and read: " + drone.fluid().getAmount());
                ItemStack item = drone.toItem();
                helper.assertTrue(item.get(ModDataComponents.HELPER_FLUID.get()) != null, "the drone's item holds no fluid");
                removeDrones(level, pos);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, item);
                item.use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND);
                var set = level.getEntitiesOfClass(HelperDrone.class, new AABB(player.blockPosition()).inflate(8));
                helper.assertTrue(set.size() == 1 && set.get(0).fluid().getAmount() == 1_234, "set down, it carries "
                        + set.stream().map(each -> each.fluid().getAmount()).toList());

                CompoundTag gone = new CompoundTag();
                gone.putString("id", "gone_mod:sludge");
                gone.putInt("amount", 500);
                CompoundTag withGone = set.get(0).saveWithoutId(new CompoundTag());
                withGone.put("fluid", gone.copy());
                set.get(0).load(withGone);
                helper.assertTrue(set.get(0).fluid().isEmpty() && gone.equals(set.get(0).fluidTag()), "an unknown fluid read as " + set.get(0).fluidTag());
                helper.assertTrue(gone.equals(set.get(0).saveWithoutId(new CompoundTag()).getCompound("fluid")), "an unknown fluid was not written back");
                var onItem = set.get(0).toItem().get(ModDataComponents.HELPER_FLUID.get());
                helper.assertTrue(onItem != null && gone.equals(onItem.copyTag()), "its item holds " + onItem);
            } finally {
                removeDrones(level, pos);
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }
}
