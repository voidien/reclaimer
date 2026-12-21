package com.voidreclaimer.gametest.machines;

import com.simibubi.create.content.fluids.OpenEndedPipe;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModFluids;
import net.createmod.catnip.math.BlockFace;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Our fluids poured into the world ({@code machine/PouredFluid}, the owner's answers of 2026-12-21, n1221h-fluid-*): in deep space a bucket
 * pours one still block that an empty bucket takes back up; where there is world-down gravity (Ruined Earth) the same fluid flows as water
 * does; and Create's open pipe end pours a source block out and drains it back, leaving nothing behind in zero-G.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PouredFluidGameTests {
    private static final BlockPos SPACE = new BlockPos(1_586_000, 80, 0);
    private static final BlockPos EARTH = new BlockPos(1_587_000, 200, 0);
    private static final BlockPos PIPE = new BlockPos(1_588_000, 80, 0);

    private PouredFluidGameTests() {}

    /** How many blocks of {@code fluid} (source or flowing) lie within {@code radius} of {@code at}. */
    private static int blocksOf(Level level, BlockPos at, int radius, ModFluids.Entry fluid) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-radius, -radius, -radius), at.offset(radius, radius, radius))) {
            if (level.getFluidState(pos).getType().isSame(fluid.source().get())) {
                count++;
            }
        }
        return count;
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBucketPouredInDeepSpaceStaysOneStillBlockAndComesBackUp(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, SPACE, 8, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, SPACE.getX() + 0.5, SPACE.getY(), SPACE.getZ() + 0.5);
            // Looking straight down at a stone three blocks under the eye: the bucket pours on its top face.
            player.setYRot(0f);
            player.setXRot(90f);
            BlockPos stone = BlockPos.containing(player.getEyePosition()).below(3);
            BlockPos poured = stone.above();
            space.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
            ModFluids.Entry coolant = ModFluids.COOLANT_FLUID;
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(coolant.bucket().get()));
            TestPlayers.use(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(space.getFluidState(poured).isSourceOfType(coolant.source().get()),
                    "the bucket poured no Coolant source on the stone: " + space.getBlockState(poured));
            helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "the hand holds " + player.getMainHandItem() + ", not the empty bucket");
            helper.startSequence().thenExecuteAfter(40, () -> {
                int blocks = blocksOf(space, poured, 5, coolant);
                helper.assertTrue(space.getFluidState(poured).isSourceOfType(coolant.source().get()), "the poured source is gone after 40 ticks");
                helper.assertTrue(blocks == 1, "the pour spread to " + blocks + " blocks in zero-G");
                TestPlayers.use(player, InteractionHand.MAIN_HAND);
                helper.assertTrue(player.getMainHandItem().is(coolant.bucket().get()), "the empty bucket took nothing up: " + player.getMainHandItem());
                helper.assertTrue(space.getBlockState(poured).isAir(), "the block is still there after it was taken up: " + space.getBlockState(poured));
                space.setBlock(stone, Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
            }).thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theSameFluidFlowsOnRuinedEarth(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        helper.assertTrue(earth != null, "ruined_earth is not loaded");
        TestAreas.inEntityTickingArea(helper, earth, EARTH, 6, () -> {
            ModFluids.Entry coolant = ModFluids.COOLANT_FLUID;
            BlockPos floor = EARTH.below();
            BlockPos.betweenClosed(floor.offset(-4, 0, -4), floor.offset(4, 0, 4)).forEach(pos -> earth.setBlock(pos, Blocks.STONE.defaultBlockState(), 3));
            earth.setBlock(EARTH, coolant.source().get().defaultFluidState().createLegacyBlock(), 3);
            helper.assertTrue(earth.getFluidState(EARTH).isSourceOfType(coolant.source().get()), "no Coolant source was set on Earth");
            helper.startSequence().thenExecuteAfter(40, () -> {
                int blocks = blocksOf(earth, EARTH, 5, coolant);
                BlockPos.betweenClosed(EARTH.offset(-6, -1, -6), EARTH.offset(6, 5, 6)).forEach(pos -> earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3));
                helper.assertTrue(blocks > 1, "the Coolant did not flow on Earth: " + blocks + " block after 40 ticks");
            }).thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anOpenPipeEndPoursASourceAndDrainsItBackLeavingNothingInZeroG(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, PIPE, 4, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ModFluids.Entry silicon = ModFluids.LIQUID_SILICON;
            // Create's own open end of a pipe at PIPE facing up, as a pipe's end holds it; its handler is what a pump fills and drains.
            OpenEndedPipe end = new OpenEndedPipe(new BlockFace(PIPE, Direction.UP));
            end.manageSource(space, null);
            IFluidHandler handler = end.provideHandler().getCapability();
            BlockPos out = PIPE.above();
            int filled = handler.fill(new FluidStack(silicon.source().get(), 1000), IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 1000, "the open end took " + filled + " mB");
            // Create's open end pours the bucketful it holds at the next push, as a pump's next tick does.
            handler.fill(new FluidStack(silicon.source().get(), 1000), IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(space.getFluidState(out).isSourceOfType(silicon.source().get()),
                    "the open end poured no Liquid Silicon source: " + space.getBlockState(out));
            helper.startSequence().thenExecuteAfter(20, () -> {
                helper.assertTrue(blocksOf(space, out, 3, silicon) == 1, "the pipe's pour spread in zero-G");
                FluidStack drained = handler.drain(1000, IFluidHandler.FluidAction.EXECUTE);
                helper.assertTrue(drained.getFluid().isSame(silicon.source().get()) && drained.getAmount() == 1000,
                        "the open end drained " + drained.getAmount() + " mB of " + drained.getFluid());
            }).thenExecuteAfter(20, () -> {
                int left = blocksOf(space, out, 3, silicon);
                helper.assertTrue(left == 0, "the drained pour left " + left + " block of Liquid Silicon behind: " + space.getBlockState(out));
            }).thenSucceed();
        });
    }
}
