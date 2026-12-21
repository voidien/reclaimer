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
 * Matter Extractor out only; a real Create pump moves it into a Create tank with its kind, and an open pipe end pours a bucket of it as one
 * pool of that kind and drains the pool back (n1221h-fluid-blocks-which).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DustFluidGameTests {
    private static final BlockPos AREA = new BlockPos(1_577_000, 80, 0);

    private DustFluidGameTests() {}

    /** The pools of dust on the six sides of {@code pipe}. */
    private static List<com.voidreclaimer.dust.DustPoolBlockEntity> pools(ServerLevel level, BlockPos pipe) {
        List<com.voidreclaimer.dust.DustPoolBlockEntity> pools = new java.util.ArrayList<>();
        for (Direction side : Direction.values()) {
            if (level.getBlockEntity(pipe.relative(side)) instanceof com.voidreclaimer.dust.DustPoolBlockEntity pool) {
                pools.add(pool);
            }
        }
        return pools;
    }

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

    /** Create's own open pipe end pours a bucket of dust as one still pool of its kind, saved with it, and drains it back whole. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anOpenPipeEndPoursAPoolThatKeepsItsKindThroughASaveAndDrainsBackWhole(GameTestHelper helper) {
        BlockPos pipe = AREA.offset(0, 0, 80);
        BlockPos out = pipe.above();
        TestAreas.inLoadedArea(helper, pipe, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(out, Blocks.AIR.defaultBlockState(), 3);
            // Create's own open end of a pipe at `pipe` facing up, as a pipe's end holds it; its handler is what a pump fills and drains.
            com.simibubi.create.content.fluids.OpenEndedPipe end =
                    new com.simibubi.create.content.fluids.OpenEndedPipe(new net.createmod.catnip.math.BlockFace(pipe, Direction.UP));
            end.manageSource(level, null);
            IFluidHandler handler = end.provideHandler().getCapability();
            int filled = handler.fill(DustFluid.stack(DustKinds.METALLIC, 10f), IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 1000, "the open end took " + filled + " mB of dust");
            handler.fill(DustFluid.stack(DustKinds.METALLIC, 10f), IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(level.getBlockState(out).is(ModBlocks.DUST_POOL.get()), "the open end poured no pool: " + level.getBlockState(out));
            helper.assertTrue(level.getFluidState(out).getType() == DustFluid.SOURCE.get(), "a pool's fluid is " + level.getFluidState(out));
            com.voidreclaimer.dust.DustPoolBlockEntity pool = (com.voidreclaimer.dust.DustPoolBlockEntity) level.getBlockEntity(out);
            helper.assertTrue(DustKinds.METALLIC.equals(pool.kind()), "the pool is of " + pool.kind());
            int more = handler.fill(DustFluid.stack(DustKinds.METALLIC, 10f), IFluidHandler.FluidAction.SIMULATE);
            helper.assertTrue(more == 0, "the open end would take " + more + " mB more with the pool in its way");
            // Saved and loaded as a chunk's save does it, a known kind and a kind no pack knows (kept, not dropped).
            for (net.minecraft.resources.ResourceLocation kind : List.of(DustKinds.METALLIC, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("gone_mod", "stardust"))) {
                pool.setKind(kind);
                net.minecraft.nbt.CompoundTag saved = pool.saveWithFullMetadata(level.registryAccess());
                var loaded = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(out, level.getBlockState(out), saved, level.registryAccess());
                helper.assertTrue(loaded instanceof com.voidreclaimer.dust.DustPoolBlockEntity again && kind.equals(again.kind()),
                        "a pool of " + kind + " loaded as " + (loaded instanceof com.voidreclaimer.dust.DustPoolBlockEntity again ? again.kind() : loaded));
            }
            pool.setKind(DustKinds.METALLIC);
            helper.startSequence().thenExecuteAfter(20, () -> {
                helper.assertTrue(level.getBlockState(out).is(ModBlocks.DUST_POOL.get()), "the pool did not stay: " + level.getBlockState(out));
                FluidStack drained = handler.drain(1000, IFluidHandler.FluidAction.EXECUTE);
                helper.assertTrue(drained.getAmount() == 1000 && DustFluid.kindOf(drained).equals(java.util.Optional.of(DustKinds.METALLIC)),
                        "the open end drained " + drained.getAmount() + " mB of " + DustFluid.kindOf(drained));
                helper.assertTrue(level.getBlockState(out).isAir(), "the drained pool left " + level.getBlockState(out));
            }).thenSucceed();
        });
    }

    /** Create's hose pulley knows a fluid by its block alone, so it would lose a pool's kind both ways: it lets no dust out and leaves a pool be. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHosePulleyNeitherPoursDustNorDrainsAPool(GameTestHelper helper) {
        BlockPos dustPulley = AREA.offset(0, 0, 60);
        BlockPos waterPulley = dustPulley.east(4);
        BlockPos pool = dustPulley.below();
        BlockPos water = waterPulley.below();
        TestAreas.inLoadedArea(helper, dustPulley, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Runnable clear = () -> BlockPos.betweenClosed(dustPulley.offset(-2, -3, -2), waterPulley.offset(2, 1, 2))
                    .forEach(at -> level.setBlock(at, Blocks.AIR.defaultBlockState(), 2));
            clear.run();
            // Each hose hangs one block down into a one-block stone cup.
            for (BlockPos in : List.of(pool, water)) {
                for (Direction side : Direction.values()) {
                    if (side != Direction.UP) {
                        level.setBlock(in.relative(side), Blocks.STONE.defaultBlockState(), 3);
                    }
                }
            }
            IFluidHandler dustHose = hosePulley(level, dustPulley);
            IFluidHandler waterHose = hosePulley(level, waterPulley);
            helper.assertTrue(waterHose.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.SIMULATE) > 0, "a hose pulley over an empty cup takes no water");
            int taken = dustHose.fill(DustFluid.stack(DustKinds.METALLIC, 10f), IFluidHandler.FluidAction.SIMULATE);
            helper.assertTrue(taken == 0, "a hose pulley took " + taken + " mB of dust");
            level.setBlock(water, Blocks.WATER.defaultBlockState(), 3);
            com.voidreclaimer.dust.DustPour.pour(level, pool, DustFluid.stack(DustKinds.METALLIC, 10f), false);
            helper.startSequence()
                    // Its search runs over a few ticks: the pulley over water says when one has had time to find its block.
                    .thenWaitUntil(() -> {
                        FluidStack dust = dustHose.drain(1000, IFluidHandler.FluidAction.EXECUTE);
                        helper.assertTrue(dust.isEmpty(), "a hose pulley drained " + dust.getAmount() + " mB of dust, kind " + DustFluid.kindOf(dust));
                        helper.assertTrue(waterHose.drain(1000, IFluidHandler.FluidAction.EXECUTE).getAmount() == 1000, "the other hose pulley has drained no water yet");
                    })
                    .thenExecuteFor(20, () -> {
                        FluidStack dust = dustHose.drain(1000, IFluidHandler.FluidAction.EXECUTE);
                        helper.assertTrue(dust.isEmpty(), "a hose pulley drained " + dust.getAmount() + " mB of dust, kind " + DustFluid.kindOf(dust));
                    })
                    .thenExecute(() -> {
                        helper.assertTrue(level.getBlockEntity(pool) instanceof com.voidreclaimer.dust.DustPoolBlockEntity left && DustKinds.METALLIC.equals(left.kind()),
                                "under the hose pulley the pool is " + level.getBlockState(pool));
                        clear.run();
                    })
                    .thenSucceed();
        });
    }

    /** A Create hose pulley at {@code at} with its hose one block down, and what a pump at it fills and drains. */
    private static IFluidHandler hosePulley(ServerLevel level, BlockPos at) {
        level.setBlock(at, com.simibubi.create.AllBlocks.HOSE_PULLEY.getDefaultState(), 3);
        var pulley = level.getBlockEntity(at);
        net.minecraft.nbt.CompoundTag tag = pulley.saveWithoutMetadata(level.registryAccess());
        net.minecraft.nbt.CompoundTag offset = tag.getCompound("Offset");
        offset.putFloat("Value", 1f);
        offset.putFloat("Target", 1f);
        tag.put("Offset", offset);
        pulley.loadWithComponents(tag, level.registryAccess());
        return level.getCapability(Capabilities.FluidHandler.BLOCK, at, null);
    }

    /** A real pump carries a tank's dust into a Create Fluid Tank, kind and all; pumped at an open pipe end, one bucket comes out as a pool. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aCreatePumpMovesDustWithItsKindAndAnOpenPipeEndPoursOnePoolOfIt(GameTestHelper helper) {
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
        List<BlockPos> all = List.of(pos, pipe, pump, into, cog, motor, openTank, openPump, openPipe, openCog, openMotor, openPipe.east(),
                openPipe.above(), openPipe.below(), openPipe.north(), openPipe.south());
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
            // The open line: tank, pump, one glass pipe, which is straight, so its east end alone opens on air (a plain pipe set down alone is
            // open on every side, and splits the dust among them, less than a bucket at each).
            level.setBlock(openPipe, com.simibubi.create.AllBlocks.GLASS_FLUID_PIPE.getDefaultState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.X), 3);
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        IFluidHandler tankFluids = level.getCapability(Capabilities.FluidHandler.BLOCK, into, null);
                        FluidStack got = tankFluids == null ? FluidStack.EMPTY : tankFluids.getFluidInTank(0);
                        helper.assertTrue(got.getAmount() >= 300, "the pump drew " + got.getAmount() + " mB into the Create tank, the Dust Tank holds "
                                + from.held().get(DustKinds.CARBON));
                    })
                    .thenWaitUntil(() -> helper.assertTrue(!pools(level, openPipe).isEmpty(),
                            "the open pipe has poured no pool; its Dust Tank holds " + open.held().get(DustKinds.CARBON)))
                    .thenExecuteAfter(20, () -> {
                        try {
                            FluidStack got = level.getCapability(Capabilities.FluidHandler.BLOCK, into, null).getFluidInTank(0);
                            helper.assertTrue(DustFluid.kindOf(got).equals(java.util.Optional.of(DustKinds.CARBON)), "the Create tank holds " + DustFluid.kindOf(got));
                            float moved = 20f - from.held().get(DustKinds.CARBON);
                            helper.assertTrue(Math.abs(moved - DustFluid.dust(got.getAmount())) < 0.02f,
                                    "the Dust Tank lost " + moved + " dust and the Create tank holds " + got.getAmount() + " mB");
                            // The open end lets out one bucket as a pool of its kind, and no more while the pool stands in its way.
                            List<com.voidreclaimer.dust.DustPoolBlockEntity> pools = pools(level, openPipe);
                            float out = 20f - open.held().get(DustKinds.CARBON);
                            helper.assertTrue(pools.size() == 1 && Math.abs(out - 10f) < 0.05f, "the open pipe let " + out + " dust out as " + pools.size() + " pools");
                            helper.assertTrue(pools.stream().allMatch(pool -> DustKinds.CARBON.equals(pool.kind())),
                                    "pools of " + pools.stream().map(com.voidreclaimer.dust.DustPoolBlockEntity::kind).toList());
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
