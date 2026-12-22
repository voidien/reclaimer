package com.voidreclaimer.gametest.machines;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.hosePulley.HosePulleyBlock;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import com.simibubi.create.content.fluids.transfer.FluidDrainingBehaviour;
import com.simibubi.create.content.fluids.transfer.FluidManipulationBehaviour.BottomlessFluidMode;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.simpleRelays.CogWheelBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.infrastructure.config.AllConfigs;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustFluid;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.dust.DustPoolBlockEntity;
import com.voidreclaimer.dust.DustPour;
import com.voidreclaimer.dust.DustTankBlockEntity;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Dust through a Create hose pulley ({@code dust/DustHose}, the owner's answer of 2026-12-22, n1221i-dust-pour-hose): it pours pools of the
 * dust's kind and drains them back, and no dust is made or lost either way, across a save, with two kinds about, or at the limits where Create
 * swallows a fluid or draws one from nothing. Each hose hangs one block down into a stone cup, three blocks long.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DustHoseGameTests {
    private static final BlockPos BOTH_WAYS = new BlockPos(1_662_000, 80, 0);
    private static final BlockPos KINDS = new BlockPos(1_663_000, 80, 0);
    private static final BlockPos LIMITS = new BlockPos(1_664_000, 80, 0);
    private static final ResourceLocation GONE = ResourceLocation.fromNamespaceAndPath("gone_mod", "stardust");
    private static final int CUP = 3;

    private DustHoseGameTests() {}

    /** An empty cup under a new hose pulley at {@code at}: its cells are the block below the pulley and the two east of that. */
    private static IFluidHandler overACup(ServerLevel level, BlockPos at) {
        clear(level, at);
        for (int x = -1; x <= CUP; x++) {
            for (int z = -1; z <= 1; z++) {
                level.setBlock(at.offset(x, -2, z), Blocks.STONE.defaultBlockState(), 3);
                if (x < 0 || x == CUP || z != 0) {
                    level.setBlock(at.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 3);
                }
            }
        }
        return pulley(level, at, null);
    }

    private static void clear(ServerLevel level, BlockPos at) {
        BlockPos.betweenClosed(at.offset(-4, -3, -2), at.offset(4, 2, 2)).forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2));
    }

    /** A hose pulley at {@code at}, its pipe side west, its hose one block down; with everything else of {@code saved}, when there is one. */
    private static IFluidHandler pulley(ServerLevel level, BlockPos at, CompoundTag saved) {
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at, AllBlocks.HOSE_PULLEY.getDefaultState().setValue(HosePulleyBlock.HORIZONTAL_FACING, Direction.NORTH), 3);
        var pulley = level.getBlockEntity(at);
        CompoundTag tag = saved != null ? saved : pulley.saveWithoutMetadata(level.registryAccess());
        CompoundTag offset = tag.getCompound("Offset");
        offset.putFloat("Value", 1f);
        offset.putFloat("Target", 1f);
        tag.put("Offset", offset);
        pulley.loadWithComponents(tag, level.registryAccess());
        return level.getCapability(Capabilities.FluidHandler.BLOCK, at, null);
    }

    /** Millibuckets of each kind standing as pools in and over the cup under {@code at}; a pool with no kind counts as "none". */
    private static Map<String, Integer> pools(ServerLevel level, BlockPos at) {
        Map<String, Integer> pools = new HashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-4, -3, -2), at.offset(4, 2, 2))) {
            if (level.getBlockEntity(pos) instanceof DustPoolBlockEntity pool) {
                pools.merge(pool.kind() == null ? "none" : pool.kind().toString(), DustPour.POOL_MB, Integer::sum);
            }
        }
        return pools;
    }

    private static int inHose(IFluidHandler hose) {
        return ((com.simibubi.create.content.fluids.hosePulley.HosePulleyFluidHandler) hose).getInternalTank().getFluidAmount();
    }

    private static void pool(ServerLevel level, BlockPos at, ResourceLocation kind) {
        DustPour.pour(level, at, DustFluid.stack(kind, 10f), false);
    }

    /** Poured until the cup and the hose's own tank are full, saved and loaded, then drained dry: to the millibucket, and all of its kind. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aHosePulleyPoursPoolsOfItsKindAndDrainsThemBackWholeAcrossASave(GameTestHelper helper) {
        String metallic = DustKinds.METALLIC.toString();
        TestAreas.inLoadedArea(helper, BOTH_WAYS, 5, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            IFluidHandler[] hose = {overACup(level, BOTH_WAYS)};
            helper.assertTrue(hose[0].fill(new FluidStack(DustFluid.SOURCE.get(), 1000), FluidAction.EXECUTE) == 0, "a hose pulley took dust with no kind");
            int[] in = {0};
            int[] out = {0};
            helper.startSequence().thenWaitUntil(() -> {
                in[0] += hose[0].fill(DustFluid.stack(DustKinds.METALLIC, 7f), FluidAction.EXECUTE);
                int standing = pools(level, BOTH_WAYS).getOrDefault(metallic, 0);
                if (in[0] != standing + inHose(hose[0])) {
                    helper.fail(in[0] + " mB went in, " + standing + " mB stand as pools and the hose holds " + inHose(hose[0]));
                }
                helper.assertTrue(standing == CUP * 1000 && inHose(hose[0]) == 1500, "the cup holds " + standing + " mB and the hose " + inHose(hose[0]));
            }).thenExecute(() -> {
                CompoundTag saved = level.getBlockEntity(BOTH_WAYS).saveWithoutMetadata(level.registryAccess());
                hose[0] = pulley(level, BOTH_WAYS, saved);
                FluidStack held = hose[0].getFluidInTank(0);
                helper.assertTrue(held.getAmount() == 1500 && DustFluid.kindOf(held).equals(java.util.Optional.of(DustKinds.METALLIC)),
                        "after a save the hose holds " + held.getAmount() + " mB of " + DustFluid.kindOf(held));
            }).thenWaitUntil(() -> {
                // Only what comes up as metallic counts, so a bucket that lost its kind is missing at the end.
                FluidStack drained = hose[0].drain(700, FluidAction.EXECUTE);
                out[0] += DustFluid.kindOf(drained).equals(java.util.Optional.of(DustKinds.METALLIC)) ? drained.getAmount() : 0;
                helper.assertTrue(pools(level, BOTH_WAYS).isEmpty() && inHose(hose[0]) == 0, "still to drain: " + pools(level, BOTH_WAYS));
            }).thenExecute(() -> {
                helper.assertTrue(out[0] == in[0], in[0] + " mB went in and " + out[0] + " came out as metallic");
                clear(level, BOTH_WAYS);
            }).thenSucceed();
        });
    }

    /**
     * Three kinds of pool, one of them no pack knows and one over another away from the hose, under a hose that still holds a fourth: a drain
     * gives the hose's own first and takes no pool it can't keep, then every pool comes up as its kind; one with no kind stays.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aHosePulleyHoldingAnotherKindTakesUpNoPoolAndEveryKindComesUpAsItself(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, KINDS, 5, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            IFluidHandler hose = overACup(level, KINDS);
            pool(level, KINDS.below(), DustKinds.ICE);
            pool(level, KINDS.below().east(), DustKinds.METALLIC);
            pool(level, KINDS.east(), GONE);
            level.setBlock(KINDS.below().east(2), ModBlocks.DUST_POOL.get().defaultBlockState(), 3);
            Map<String, Integer> all = pools(level, KINDS);
            helper.assertTrue(all.size() == 4, "the cup holds " + all);
            helper.assertTrue(hose.fill(DustFluid.stack(DustKinds.CARBON, 5f), FluidAction.EXECUTE) == 500, "the hose took no half bucket of carbon");
            helper.assertTrue(hose.fill(DustFluid.stack(DustKinds.ICE, 5f), FluidAction.EXECUTE) == 0, "the hose took ice in with its carbon");
            FluidDrainingBehaviour drainer = BlockEntityBehaviour.get(level, KINDS, FluidDrainingBehaviour.TYPE);
            Map<String, Integer> up = new HashMap<>();
            helper.startSequence().thenWaitUntil(() -> {
                // A drain tried and not made, which is what starts the pulley's own search.
                drainer.pullNext(KINDS.below(), true);
                helper.assertTrue(!drainer.getDrainableFluid(KINDS.below()).isEmpty(), "the hose has found no pool");
            })
                    .thenExecute(() -> {
                        FluidStack asked = hose.drain(DustFluid.stack(DustKinds.CARBON, 4f), FluidAction.EXECUTE);
                        helper.assertTrue(asked.getAmount() == 400 && inHose(hose) == 100, "asked for 400 mB of carbon it gave " + asked.getAmount());
                        FluidStack own = hose.drain(1000, FluidAction.EXECUTE);
                        helper.assertTrue(own.getAmount() == 100 && DustFluid.kindOf(own).equals(java.util.Optional.of(DustKinds.CARBON)),
                                "it gave " + own.getAmount() + " mB of " + DustFluid.kindOf(own) + " and not its own 100 of carbon");
                        FluidStack none = hose.drain(DustFluid.stack(DustKinds.CARBON, 10f), FluidAction.EXECUTE);
                        helper.assertTrue(none.isEmpty(), "asked for carbon with none left it gave " + none.getAmount() + " mB of " + DustFluid.kindOf(none));
                        helper.assertTrue(pools(level, KINDS).equals(all), "a drain that gave none of them left the pools " + pools(level, KINDS));
                    }).thenWaitUntil(() -> {
                        FluidStack drained = hose.drain(1000, FluidAction.EXECUTE);
                        if (!drained.isEmpty()) {
                            up.merge(DustFluid.kindOf(drained).map(ResourceLocation::toString).orElse("none"), drained.getAmount(), Integer::sum);
                        }
                        helper.assertTrue(pools(level, KINDS).size() == 1 && inHose(hose) == 0, "still standing: " + pools(level, KINDS) + ", up: " + up);
                    }).thenExecuteFor(20, () -> {
                        FluidStack more = hose.drain(1000, FluidAction.EXECUTE);
                        helper.assertTrue(more.isEmpty(), "the pool with no kind gave " + more.getAmount() + " mB");
                    }).thenExecute(() -> {
                        helper.assertTrue(up.equals(Map.of(DustKinds.ICE.toString(), 1000, DustKinds.METALLIC.toString(), 1000, GONE.toString(), 1000)), "up came " + up);
                        helper.assertTrue(pools(level, KINDS).equals(Map.of("none", 1000)), "left standing: " + pools(level, KINDS));
                        clear(level, KINDS);
                    }).thenSucceed();
        });
    }

    private static final String LIMIT_BATCH = "dust_hose_limits";

    private static void limits(int threshold, BottomlessFluidMode mode, boolean place) {
        AllConfigs.server().fluids.hosePulleyBlockThreshold.set(threshold);
        AllConfigs.server().fluids.bottomlessFluidMode.set(mode);
        AllConfigs.server().fluids.fluidFillPlaceFluidSourceBlocks.set(place);
    }

    @AfterBatch(batch = LIMIT_BATCH)
    public static void createsLimitsBack(ServerLevel level) {
        limits(10_000, BottomlessFluidMode.ALLOW_BY_TAG, true);
    }

    /**
     * Where Create swallows a fluid or draws one from nothing, dust does neither: with every lake of two blocks bottomless a cup of three gives
     * three buckets and takes three, with pulleys set to place nothing they take only a tankful, and so does a hose out past the world's floor.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = LIMIT_BATCH)
    public static void aHosePulleyMakesAndLosesNoDustAtCreatesLimits(GameTestHelper helper) {
        BlockPos floor = LIMITS.atY(TestPlayers.deepSpace(helper).getMinBuildHeight());
        TestAreas.inLoadedArea(helper, LIMITS, 5, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            limits(2, BottomlessFluidMode.ALLOW_ALL, true);
            IFluidHandler hose = overACup(level, LIMITS);
            for (int x = 0; x < CUP; x++) {
                pool(level, LIMITS.offset(x, -1, 0), DustKinds.ICE);
            }
            // Never null: a step whose assertion failed still lets the next one run, whose own error would hide it.
            IFluidHandler[] low = {hose};
            int[] moved = {0};
            helper.startSequence().thenExecuteFor(100, () -> moved[0] += hose.drain(1000, FluidAction.EXECUTE).getAmount()).thenExecute(() -> {
                helper.assertTrue(moved[0] == CUP * 1000 && pools(level, LIMITS).isEmpty(), CUP + " pools gave " + moved[0] + " mB and left " + pools(level, LIMITS));
                moved[0] = 0;
            }).thenExecuteFor(100, () -> moved[0] += hose.fill(DustFluid.stack(DustKinds.ICE, 10f), FluidAction.EXECUTE)).thenExecute(() -> {
                int standing = pools(level, LIMITS).getOrDefault(DustKinds.ICE.toString(), 0);
                helper.assertTrue(standing > 0 && moved[0] == standing + inHose(hose), "past the limit it took " + moved[0] + " mB, and " + standing
                        + " stand and " + inHose(hose) + " are in the hose");
                limits(10_000, BottomlessFluidMode.ALLOW_BY_TAG, false);
                low[0] = overACup(level, LIMITS);
                moved[0] = 0;
            }).thenExecuteFor(20, () -> moved[0] += low[0].fill(DustFluid.stack(DustKinds.ICE, 10f), FluidAction.EXECUTE)).thenExecute(() -> {
                helper.assertTrue(moved[0] == inHose(low[0]) && pools(level, LIMITS).isEmpty(), "set to place nothing it took " + moved[0] + " mB and holds " + inHose(low[0]));
                clear(level, LIMITS);
                createsLimitsBack(level);
                low[0] = pulley(level, floor, null);
                moved[0] = 0;
            }).thenExecuteFor(20, () -> moved[0] += low[0].fill(DustFluid.stack(DustKinds.ICE, 10f), FluidAction.EXECUTE)).thenExecute(() -> {
                helper.assertTrue(moved[0] == inHose(low[0]), "past the world's floor it took " + moved[0] + " mB and holds " + inHose(low[0]));
                level.setBlock(floor, Blocks.AIR.defaultBlockState(), 3);
            }).thenSucceed();
        });
    }

    /** A real pump pushes a Dust Tank's dust down a hose pulley: pools of its kind in the cup, and nothing lost on the way. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aPumpPoursADustTankThroughAHosePulley(GameTestHelper helper) {
        BlockPos at = BOTH_WAYS.offset(0, 0, 40);
        BlockPos pump = at.west();
        BlockPos from = pump.west();
        TestAreas.inLoadedArea(helper, at, 5, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            IFluidHandler hose = overACup(level, at);
            level.setBlock(from, ModBlocks.DUST_TANK.get().defaultBlockState(), 3);
            DustTankBlockEntity tank = (DustTankBlockEntity) level.getBlockEntity(from);
            tank.dustSource().give(Map.of(DustKinds.CARBON, 60f), false);
            level.setBlock(pump, AllBlocks.MECHANICAL_PUMP.getDefaultState().setValue(PumpBlock.FACING, Direction.EAST), 3);
            level.setBlock(pump.above(), AllBlocks.COGWHEEL.getDefaultState().setValue(CogWheelBlock.AXIS, Direction.Axis.X), 3);
            level.setBlock(pump.above().west(), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.EAST), 3);
            helper.startSequence().thenWaitUntil(() -> {
                int left = DustFluid.millibuckets(tank.held().get(DustKinds.CARBON));
                int standing = pools(level, at).getOrDefault(DustKinds.CARBON.toString(), 0);
                helper.assertTrue(standing == CUP * 1000, "the pump has poured " + pools(level, at) + ", the tank holds " + left);
                helper.assertTrue(Math.abs(6000 - left - standing - inHose(hose)) <= 1, "of 6000 mB the tank has " + left + ", the hose " + inHose(hose) + " and the cup " + standing);
            }).thenExecute(() -> clear(level, at)).thenSucceed();
        });
    }
}
