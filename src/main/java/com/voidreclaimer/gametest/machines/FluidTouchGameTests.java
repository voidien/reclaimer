package com.voidreclaimer.gametest.machines;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What our fluids poured into the world do to whatever is in them (the owner's answer of 2026-12-21, n1221h-fluid-touch): Liquid Silicon
 * burns as lava, Coolant Fluid slows and chills at half powder snow's pace, Bio-Nutrient Slurry slows as honey, and Nebulite Propellant
 * burns away beside lava. An armor stand stands in for a body; the block's {@code entityInside} is called as an entity's move would.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FluidTouchGameTests {
    private FluidTouchGameTests() {}

    private static ArmorStand standIn(ServerLevel level, BlockPos pos) {
        ArmorStand stand = new ArmorStand(EntityType.ARMOR_STAND, level);
        stand.setNoGravity(true);
        stand.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0f, 0f);
        level.addFreshEntity(stand);
        return stand;
    }

    private static BlockState pour(ServerLevel level, BlockPos pos, ModFluids.Entry fluid) {
        BlockState state = fluid.block().get().defaultBlockState();
        level.setBlock(pos, state, 3);
        return state;
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void liquidSiliconBurnsWhatIsInItAndWaterDoesNot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_589_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockPos hot = pos, wet = pos.east(4);
            BlockState silicon = pour(space, hot, ModFluids.LIQUID_SILICON);
            BlockState water = pour(space, wet, ModFluids.PURIFIED_WATER);
            ArmorStand burnt = standIn(space, hot), dry = standIn(space, wet);
            try {
                silicon.entityInside(space, hot, burnt);
                water.entityInside(space, wet, dry);
                helper.assertTrue(burnt.getRemainingFireTicks() > 0, "Liquid Silicon set nothing on fire: " + burnt.getRemainingFireTicks());
                helper.assertTrue(dry.getRemainingFireTicks() <= 0 && dry.getTicksFrozen() == 0, "Purified Water did something: fire "
                        + dry.getRemainingFireTicks() + ", frozen " + dry.getTicksFrozen());
            } finally {
                burnt.discard();
                dry.discard();
                space.setBlock(hot, Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(wet, Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void coolantSlowsAndChillsAtHalfPowderSnowsPace(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_590_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockState coolant = pour(space, pos, ModFluids.COOLANT_FLUID);
            ArmorStand stand = standIn(space, pos);
            stand.setDeltaMovement(new Vec3(1.0, 0.0, 0.0));
            coolant.entityInside(space, pos, stand);
            coolant.entityInside(space, pos, stand);
            double kept = stand.getDeltaMovement().x;
            helper.startSequence()
                    .thenExecuteFor(40, () -> coolant.entityInside(space, pos, stand))
                    .thenExecute(() -> {
                        int frozen = stand.getTicksFrozen();
                        stand.discard();
                        space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                        helper.assertTrue(Math.abs(kept - 0.8) < 1.0e-6, "Coolant kept " + kept + " of the speed, not 0.8 once a tick");
                        // Powder snow would have it at 40 by now; half its pace is 20, and the tick the test began on may add one.
                        helper.assertTrue(frozen >= 18 && frozen <= 24, "after 40 ticks in Coolant the stand is " + frozen + " ticks frozen, not about 20");
                    })
                    .thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void slurrySlowsAsHoneyOnceATick(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_591_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockState slurry = pour(space, pos, ModFluids.BIO_NUTRIENT_SLURRY);
            ArmorStand stand = standIn(space, pos);
            try {
                stand.setDeltaMovement(new Vec3(0.0, 0.0, 2.0));
                // Two of its blocks in one tick slow it once.
                slurry.entityInside(space, pos, stand);
                slurry.entityInside(space, pos.above(), stand);
                double kept = stand.getDeltaMovement().z;
                helper.assertTrue(Math.abs(kept - 0.8) < 1.0e-6, "Slurry left " + kept + " of 2.0, not 0.8 (honey's 0.4, once a tick)");
                helper.assertTrue(stand.getTicksFrozen() == 0 && stand.getRemainingFireTicks() <= 0, "Slurry chilled or burnt the stand");
            } finally {
                stand.discard();
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void nebuliteBurnsAwayBesideLavaAndCoolantDoesNot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_592_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockPos lava = pos;
            BlockPos[] nebulite = {pos.east(), pos.east(2), pos.east(3)};
            BlockPos cool = pos.west();
            for (BlockPos at : nebulite) {
                pour(space, at, ModFluids.NEBULITE_PROPELLANT);
            }
            pour(space, cool, ModFluids.COOLANT_FLUID);
            space.setBlock(lava, Blocks.LAVA.defaultBlockState(), 3);
            // The block beside the lava burns at once, each next one two ticks on.
            helper.startSequence().thenExecuteAfter(20, () -> {
                StringBuilder left = new StringBuilder();
                for (BlockPos at : nebulite) {
                    if (space.getFluidState(at).getType().isSame(ModFluids.NEBULITE_PROPELLANT.source().get())) {
                        left.append(at.toShortString()).append("; ");
                    }
                }
                boolean coolantStays = space.getFluidState(cool).getType().isSame(ModFluids.COOLANT_FLUID.source().get());
                // The lava flows on down in deep space (vanilla lava keeps its own ways): take it all away.
                for (BlockPos at : BlockPos.betweenClosed(pos.offset(-2, -6, -2), pos.offset(4, 1, 2))) {
                    if (!space.getBlockState(at).isAir()) {
                        space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
                helper.assertTrue(left.isEmpty(), "Nebulite Propellant beside lava, and beside that, did not burn away: " + left);
                helper.assertTrue(coolantStays, "Coolant Fluid beside lava burnt away");
            }).thenSucceed();
        });
    }
}
