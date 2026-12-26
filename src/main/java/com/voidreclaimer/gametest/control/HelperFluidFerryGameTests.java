package com.voidreclaimer.gametest.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.dust.DustSources;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.DroneJobs;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperDroneItem;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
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

    /** Whether a client that has only just been sent {@code drone}, with what the server sends as it starts to show it, draws fluid aboard. */
    private static boolean clientSeesFluid(HelperDrone drone) {
        HelperDrone there = new HelperDrone(com.voidreclaimer.registry.ModEntities.HELPER_DRONE.get(), drone.level());
        var sent = drone.getEntityData().getNonDefaultValues();
        if (sent != null) {
            there.getEntityData().assignValues(sent);
        }
        return there.carriesFluid();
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
                    .thenExecute(() -> helper.assertTrue(clientSeesFluid(level.getEntitiesOfClass(HelperDrone.class, new AABB(pos).inflate(20)).get(0)),
                            "a client sees no fluid aboard the drone that took some"))
                    .thenWaitUntil(() -> helper.assertTrue(water(level, b) == 7_000, "the destination holds " + water(level, b) + " mB"))
                    .thenExecute(() -> {
                        try {
                            helper.assertTrue(water(level, a) == 0, "the source kept " + water(level, a) + " mB");
                            HelperDrone drone = level.getEntitiesOfClass(HelperDrone.class, new AABB(pos).inflate(20)).get(0);
                            helper.assertTrue(drone.fluid().isEmpty(), "the drone kept " + drone.fluid().getAmount() + " mB");
                            helper.assertFalse(clientSeesFluid(drone), "a client still sees fluid aboard the emptied drone");
                        } finally {
                            removeDrones(level, pos);
                            level.setBlock(a, Blocks.AIR.defaultBlockState(), 3);
                            level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
                        }
                    })
                    .thenSucceed();
        });
    }

    private static HelperLinks sneakUse(ServerLevel level, ServerPlayer player, ItemStack item, BlockPos on) {
        item.useOn(new UseOnContext(level, player, InteractionHand.MAIN_HAND, item, new BlockHitResult(Vec3.atCenterOf(on), Direction.UP, on, false)));
        return HelperDroneItem.links(item);
    }

    /**
     * A player links a ferry to tanks by hand (the first links took only inventories, so no tank could be linked): a fluid tank as source
     * and as destination; a Dust Tank after another makes the first the source, and the drone then carries its dust over, its kind kept. A
     * chest and a tank share nothing and are refused, and a miner is refused a tank.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void sneakUseLinksAFerryBetweenTanksAndItCarriesTheirDust(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_595_000, Y, 0);
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 3.5);
            ServerLevel level = player.serverLevel();
            removeDrones(level, pos);
            BlockPos dustA = pos, dustB = pos.east(6), water = pos.south(2), chest = pos.north(2);
            fresh(level, dustA, ModBlocks.DUST_TANK.get().defaultBlockState());
            fresh(level, dustB, ModBlocks.DUST_TANK.get().defaultBlockState());
            fresh(level, water, com.simibubi.create.AllBlocks.FLUID_TANK.getDefaultState());
            fresh(level, chest, Blocks.CHEST.defaultBlockState());
            player.setShiftKeyDown(true);

            ItemStack item = new ItemStack(ModItems.HELPER_DRONE.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, item);
            HelperLinks links = sneakUse(level, player, item, water);
            helper.assertTrue(links.source().equals(Optional.of(water)) && links.destination().isEmpty(), "a fluid tank as the source: " + links);
            links = sneakUse(level, player, item, chest);
            helper.assertTrue(links.source().equals(Optional.of(water)) && links.destination().isEmpty(), "a chest was taken as a fluid tank's destination: " + links);
            links = sneakUse(level, player, item, dustB);
            helper.assertTrue(links.complete() && links.destination().equals(Optional.of(dustB)), "a Dust Tank as a fluid tank's destination: " + links);

            item.set(ModDataComponents.HELPER_LINKS.get(), HelperLinks.EMPTY.withMine(pos.west(3)).madeIn(level.dimension()));
            links = sneakUse(level, player, item, water);
            helper.assertTrue(links.mining() && links.destination().isEmpty(), "a miner was sent to a fluid tank: " + links);

            item.remove(ModDataComponents.HELPER_LINKS.get());
            links = sneakUse(level, player, item, dustA);
            helper.assertTrue(links.source().isEmpty() && links.destination().equals(Optional.of(dustA)), "the first Dust Tank is a collector's: " + links);
            links = sneakUse(level, player, item, dustB);
            helper.assertTrue(links.source().equals(Optional.of(dustA)) && links.destination().equals(Optional.of(dustB)), "a second Dust Tank did not make a ferry: " + links);

            helper.assertTrue(level.getCapability(DustSources.BLOCK, dustA, null).give(Map.of(DustKinds.CARBON, 30f), false), "the first Dust Tank took no dust");
            HelperDrone.spawn(level, Vec3.atCenterOf(pos.east(3)).add(0, 2, 0), links, null);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(dust(level, dustB) >= 29.99f, "the second Dust Tank holds " + dust(level, dustB) + " of 30 Carbon Dust"))
                    .thenExecute(() -> {
                        float left = dust(level, dustA);
                        player.setShiftKeyDown(false);
                        removeDrones(level, pos);
                        for (BlockPos at : List.of(dustA, dustB, water, chest)) {
                            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        }
                        TestPlayers.remove(player);
                        helper.assertTrue(left < 0.01f, "the first Dust Tank kept " + left);
                    })
                    .thenSucceed();
        });
    }

    /** A Docking Clamp gives no fluid out: it is refused as where a ferry takes it, by hand at any click and by a computer, and is where one brings it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDockingClampIsWhereAFerryBringsFluidAndNeverWhereItTakesIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_958_000, Y, 0);
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 3.5);
            ServerLevel level = player.serverLevel();
            BlockPos clamp = pos, tank = pos.south(2);
            try {
                removeDrones(level, pos);
                fresh(level, clamp, ModBlocks.DOCKING_CLAMP.get().defaultBlockState());
                fresh(level, tank, com.simibubi.create.AllBlocks.FLUID_TANK.getDefaultState());
                player.setShiftKeyDown(true);
                ItemStack item = new ItemStack(ModItems.HELPER_DRONE.get());
                player.setItemInHand(InteractionHand.MAIN_HAND, item);
                HelperLinks links = sneakUse(level, player, item, clamp);
                helper.assertTrue(links == null || links.source().isEmpty(), "a clamp was taken as a source: " + links);
                sneakUse(level, player, item, tank);
                links = sneakUse(level, player, item, clamp);
                helper.assertTrue(links.source().equals(Optional.of(tank)) && links.destination().equals(Optional.of(clamp)), "a clamp as the destination: " + links);
                // A use with both set starts the next ferry, from there.
                links = sneakUse(level, player, item, clamp);
                helper.assertTrue(links.source().equals(Optional.of(tank)), "a clamp was taken as the next ferry's source: " + links);
                HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos.east(3)), HelperLinks.EMPTY, null);
                Optional<String> no = DroneJobs.ferry(level, drone, clamp, tank);
                helper.assertTrue(no.isPresent() && no.get().contains("at the source"), "a computer's ferry from a clamp: " + no);
                no = DroneJobs.ferry(level, drone, tank, clamp);
                helper.assertTrue(no.isEmpty(), "a computer's ferry to a clamp: " + no);
            } finally {
                player.setShiftKeyDown(false);
                removeDrones(level, pos);
                level.setBlock(clamp, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(tank, Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    private static float dust(ServerLevel level, BlockPos pos) {
        return level.getCapability(DustSources.BLOCK, pos, null).held().get(DustKinds.CARBON);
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
                helper.assertTrue(clientSeesFluid(drone), "a client sees no fluid aboard");
                drone.setFluid(FluidStack.EMPTY);
                helper.assertFalse(clientSeesFluid(drone), "a client sees fluid aboard an empty drone");
                // As a restart or a chunk loaded again makes it: a new drone, read from the save, before its first tick.
                HelperDrone again = new HelperDrone(com.voidreclaimer.registry.ModEntities.HELPER_DRONE.get(), level);
                again.load(saved);
                helper.assertTrue(clientSeesFluid(again), "a client sees no fluid aboard a drone just loaded with some");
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
                helper.assertTrue(clientSeesFluid(set.get(0)), "a client sees no fluid aboard a drone whose fluid can't be read");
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
