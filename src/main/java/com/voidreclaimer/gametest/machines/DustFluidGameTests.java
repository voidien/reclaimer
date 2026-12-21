package com.voidreclaimer.gametest.machines;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustFluid;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.dust.DustTankBlockEntity;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Dust as a fluid (the owner's answers of 2026-12-21, rows n1221c-*): one fluid carrying its kind, 100 mB a dust; a Dust Tank both ways, a
 * Matter Extractor out only; a real Create pump moves it into a Create tank with its kind, and an open pipe end lets none out.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DustFluidGameTests {
    private static final BlockPos AREA = new BlockPos(1_577_000, 80, 0);

    private DustFluidGameTests() {}

    private static DustTankBlockEntity tank(ServerLevel level, BlockPos at) {
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at, ModBlocks.DUST_TANK.get().defaultBlockState(), 3);
        return (DustTankBlockEntity) level.getBlockEntity(at);
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDustTankTakesAndGivesDustAsFluidAndAMatterExtractorOnlyGives(GameTestHelper helper) {
        BlockPos pos = AREA;
        BlockPos extractorAt = pos.east(3);
        TestAreas.inLoadedArea(helper, pos, 1, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            try {
                DustTankBlockEntity tank = tank(level, pos);
                IFluidHandler fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP);
                helper.assertTrue(fluids != null, "a Dust Tank offers no fluid handler");
                helper.assertTrue(fluids.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE) == 0, "it took water");
                helper.assertTrue(fluids.fill(new FluidStack(DustFluid.SOURCE.get(), 100), IFluidHandler.FluidAction.EXECUTE) == 0, "it took dust with no kind");
                helper.assertTrue(fluids.fill(DustFluid.stack(DustKinds.METALLIC, 2.5f), IFluidHandler.FluidAction.EXECUTE) == 250, "it would not take 250 mB");
                helper.assertTrue(Math.abs(tank.held().get(DustKinds.METALLIC) - 2.5f) < 1.0e-4f, "250 mB made " + tank.held().get(DustKinds.METALLIC) + " dust, not 2.5");
                FluidStack out = fluids.drain(120, IFluidHandler.FluidAction.EXECUTE);
                helper.assertTrue(DustFluid.kindOf(out).equals(java.util.Optional.of(DustKinds.METALLIC)) && out.getAmount() == 120,
                        "drained " + out.getAmount() + " mB of " + DustFluid.kindOf(out));
                helper.assertTrue(Math.abs(tank.held().get(DustKinds.METALLIC) - 1.3f) < 1.0e-4f, "after 120 mB it holds " + tank.held().get(DustKinds.METALLIC));
                int top = DustFluid.millibuckets(DustTankBlockEntity.capacity());
                helper.assertTrue(fluids.fill(DustFluid.stack(DustKinds.METALLIC, DustTankBlockEntity.capacity()), IFluidHandler.FluidAction.EXECUTE) == top - 130,
                        "a fill past its room took more than " + (top - 130) + " mB");
                tank.dustSource().give(Map.of(DustKinds.ICE, 0.5f), false);
                FluidStack most = fluids.drain(10, IFluidHandler.FluidAction.EXECUTE);
                helper.assertTrue(DustFluid.kindOf(most).equals(java.util.Optional.of(DustKinds.METALLIC)),
                        "a drain of any fluid took " + DustFluid.kindOf(most) + ", not the kind held most");

                level.setBlock(extractorAt, ModBlocks.MATTER_EXTRACTOR.get().defaultBlockState(), 3);
                IFluidHandler extractor = level.getCapability(Capabilities.FluidHandler.BLOCK, extractorAt, Direction.UP);
                helper.assertTrue(extractor != null, "a Matter Extractor offers no fluid handler");
                helper.assertTrue(extractor.fill(DustFluid.stack(DustKinds.METALLIC, 1f), IFluidHandler.FluidAction.EXECUTE) == 0, "a Matter Extractor took dust in");
                var source = level.getCapability(com.voidreclaimer.api.dust.DustSources.BLOCK, extractorAt, null);
                helper.assertTrue(source != null && source.give(Map.of(DustKinds.ICE, 2f), false), "the extractor's store took no ice to give");
                FluidStack ice = extractor.drain(DustFluid.stack(DustKinds.ICE, 1.5f), IFluidHandler.FluidAction.EXECUTE);
                helper.assertTrue(ice.getAmount() == 150 && DustFluid.kindOf(ice).equals(java.util.Optional.of(DustKinds.ICE)), "the extractor gave " + ice.getAmount() + " mB");
            } finally {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(extractorAt, Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }

    /** A real pump carries a tank's dust into a Create Fluid Tank, kind and all; pumped at an open pipe end, none comes out. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aCreatePumpMovesDustWithItsKindAndAnOpenPipeEndLetsNoneOut(GameTestHelper helper) {
        BlockPos pos = AREA.offset(0, 0, 20);
        BlockPos pipe = pos.east();
        BlockPos pump = pipe.east();
        BlockPos into = pump.east();
        BlockPos cog = pump.below();
        BlockPos motor = cog.east();
        BlockPos openTank = pos.offset(0, 0, 6);
        BlockPos openPump = openTank.east();
        BlockPos openPipe = openPump.east();
        BlockPos openCog = openPump.below();
        BlockPos openMotor = openCog.east();
        List<BlockPos> all = List.of(pos, pipe, pump, into, cog, motor, openTank, openPump, openPipe, openCog, openMotor, openPipe.east());
        TestAreas.inLoadedArea(helper, pos.east(2), 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Runnable clear = () -> all.forEach(at -> level.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
            clear.run();
            DustTankBlockEntity from = tank(level, pos);
            DustTankBlockEntity open = tank(level, openTank);
            from.dustSource().give(Map.of(DustKinds.CARBON, 20f), false);
            open.dustSource().give(Map.of(DustKinds.CARBON, 20f), false);
            level.setBlock(pipe, com.simibubi.create.AllBlocks.FLUID_PIPE.getDefaultState(), 3);
            level.setBlock(into, com.simibubi.create.AllBlocks.FLUID_TANK.getDefaultState(), 3);
            for (BlockPos[] line : new BlockPos[][] {{pump, cog, motor}, {openPump, openCog, openMotor}}) {
                level.setBlock(line[0], com.simibubi.create.AllBlocks.MECHANICAL_PUMP.getDefaultState()
                        .setValue(com.simibubi.create.content.fluids.pump.PumpBlock.FACING, Direction.EAST), 3);
                level.setBlock(line[1], com.simibubi.create.AllBlocks.COGWHEEL.getDefaultState()
                        .setValue(com.simibubi.create.content.kinetics.simpleRelays.CogWheelBlock.AXIS, Direction.Axis.X), 3);
                level.setBlock(line[2], com.simibubi.create.AllBlocks.CREATIVE_MOTOR.getDefaultState()
                        .setValue(com.simibubi.create.content.kinetics.motor.CreativeMotorBlock.FACING, Direction.WEST), 3);
            }
            // The open line: tank, pump, one pipe whose east end opens on air.
            level.setBlock(openPipe, com.simibubi.create.AllBlocks.FLUID_PIPE.getDefaultState(), 3);
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        IFluidHandler tankFluids = level.getCapability(Capabilities.FluidHandler.BLOCK, into, null);
                        FluidStack got = tankFluids == null ? FluidStack.EMPTY : tankFluids.getFluidInTank(0);
                        helper.assertTrue(got.getAmount() >= 300, "the pump drew " + got.getAmount() + " mB into the Create tank, the Dust Tank holds "
                                + from.held().get(DustKinds.CARBON));
                    })
                    .thenExecute(() -> {
                        try {
                            FluidStack got = level.getCapability(Capabilities.FluidHandler.BLOCK, into, null).getFluidInTank(0);
                            helper.assertTrue(DustFluid.kindOf(got).equals(java.util.Optional.of(DustKinds.CARBON)), "the Create tank holds " + DustFluid.kindOf(got));
                            float moved = 20f - from.held().get(DustKinds.CARBON);
                            helper.assertTrue(Math.abs(moved - DustFluid.dust(got.getAmount())) < 0.02f,
                                    "the Dust Tank lost " + moved + " dust and the Create tank holds " + got.getAmount() + " mB");
                            helper.assertTrue(open.held().get(DustKinds.CARBON) > 19.5f, "an open pipe end let " + (20f - open.held().get(DustKinds.CARBON)) + " dust out");
                            helper.assertTrue(level.getBlockState(openPipe.east()).isAir(), "an open pipe end put a block down: " + level.getBlockState(openPipe.east()));
                        } finally {
                            clear.run();
                        }
                    })
                    .thenSucceed();
        });
    }

    /**
     * A Create Fluid Tank holding dust keeps it, kind and all, when saved and loaded again (a world reload): the stack's kind is a data
     * component, saved with the tank's content.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aCreateTankKeepsItsDustAndKindThroughASaveAndLoad(GameTestHelper helper) {
        BlockPos pos = AREA.offset(0, 0, 40);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, com.simibubi.create.AllBlocks.FLUID_TANK.getDefaultState(), 3);
            helper.startSequence().thenExecuteAfter(2, () -> {
                try {
                    IFluidHandler fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
                    helper.assertTrue(fluids != null, "the Create tank offers no fluid handler");
                    FluidStack ice = DustFluid.stack(DustKinds.ICE, 8f);
                    int filled = fluids.fill(ice, IFluidHandler.FluidAction.EXECUTE);
                    helper.assertTrue(filled == 800, "the Create tank took " + filled + " of 800 mB of ice dust");
                    net.minecraft.world.level.block.entity.BlockEntity tank = level.getBlockEntity(pos);
                    net.minecraft.nbt.CompoundTag saved = tank.saveWithFullMetadata(level.registryAccess());
                    net.minecraft.world.level.block.entity.BlockEntity loaded = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pos,
                            level.getBlockState(pos), saved, level.registryAccess());
                    helper.assertTrue(loaded instanceof com.simibubi.create.content.fluids.tank.FluidTankBlockEntity, "the tank did not load: " + saved);
                    FluidStack back = ((com.simibubi.create.content.fluids.tank.FluidTankBlockEntity) loaded).getTankInventory().getFluid();
                    helper.assertTrue(back.getAmount() == 800 && DustFluid.kindOf(back).equals(java.util.Optional.of(DustKinds.ICE)),
                            "the loaded tank holds " + back.getAmount() + " mB of " + DustFluid.kindOf(back) + ", not 800 of ice; saved " + saved.get("TankContent"));
                } finally {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
            }).thenSucceed();
        });
    }
}
