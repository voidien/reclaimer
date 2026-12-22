package com.voidreclaimer.gametest.machines;

import com.simibubi.create.content.fluids.OpenEndedPipe;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.machine.HeldFluids;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModFluids;
import com.voidreclaimer.space.GravityFields;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.station.GravityGeneratorBlock;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Our fluids poured into the world ({@code machine/PouredFluid}, the owner's answers of 2026-12-21, n1221h-fluid-*): in deep space a bucket
 * pours one still block that an empty bucket takes back up; where there is world-down gravity (Ruined Earth) the same fluid flows as water
 * does; Create's open pipe end pours a source block out and drains it back, leaving nothing behind in zero-G; and any gravity field, whichever
 * way it pulls, lets a pool flow, which keeps still again, its flowing blocks too, where the field is gone (the owner's answers of 2026-12-22,
 * n1221i-fluid-blocks-field and n1221i-fluid-blocks-flowing).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PouredFluidGameTests {
    private static final BlockPos SPACE = new BlockPos(1_586_000, 80, 0);
    private static final BlockPos EARTH = new BlockPos(1_587_000, 200, 0);
    private static final BlockPos PIPE = new BlockPos(1_588_000, 80, 0);
    private static final BlockPos WALL = new BlockPos(1_640_000, 80, 0);
    private static final BlockPos POINT = new BlockPos(1_641_000, 80, 0);
    /** Blocks inside {@link #basin}'s rim: a source in its middle reaches them all. */
    private static final int BASIN = 49;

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

    /** A stone basin, 7 by 7 inside a rim one block high, its floor under {@code middle}: nothing poured in it runs off. */
    private static void basin(ServerLevel level, BlockPos middle) {
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                level.setBlock(middle.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 3);
                boolean rim = Math.max(Math.abs(x), Math.abs(z)) == 4;
                level.setBlock(middle.offset(x, 0, z), (rim ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 3);
            }
        }
    }

    private static void clear(ServerLevel level, BlockPos middle) {
        BlockPos.betweenClosed(middle.offset(-6, -1, -6), middle.offset(6, 6, 6)).forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2));
    }

    /** A Gravity Generator running at {@code pos} with a full buffer, reaching 12 blocks at full strength. */
    private static void generator(ServerLevel level, BlockPos pos, Direction facing, GravityMode mode) {
        level.setBlock(pos, ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState().setValue(GravityGeneratorBlock.FACING, facing), 3);
        GravityGeneratorBlockEntity generator = (GravityGeneratorBlockEntity) level.getBlockEntity(pos);
        generator.setMode(mode);
        generator.setRadius(12);
        generator.setStrength(1.0);
        generator.energy().receiveEnergy(generator.energyCapacity(), false);
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aPoolFlowsUnderAWallsPullKeepsStillWithoutItAndSettlesWhenItIsBack(GameTestHelper helper) {
        ModFluids.Entry coolant = ModFluids.COOLANT_FLUID;
        BlockPos wall = WALL.offset(-6, 1, 0);
        BlockPos beside = WALL.east();
        TestAreas.inLoadedArea(helper, WALL, 8, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            clear(space, WALL);
            basin(space, WALL);
            generator(space, wall, Direction.EAST, GravityMode.PLANE);
            space.setBlock(WALL, coolant.source().get().defaultFluidState().createLegacyBlock(), 3);
            helper.startSequence().thenWaitUntil(() -> {
                Vec3 pull = GravityFields.fieldsOnly(space, Vec3.atCenterOf(WALL));
                helper.assertTrue(pull.x < 0 && pull.y == 0, "the wall's field pulls " + pull + ", not sideways");
                int blocks = blocksOf(space, WALL, 5, coolant);
                helper.assertTrue(blocks == BASIN, "under a wall's pull the pool has " + blocks + " of " + BASIN + " blocks");
            }).thenExecute(() -> space.setBlock(wall, Blocks.AIR.defaultBlockState(), 3)).thenExecuteAfter(5, () -> {
                // The source goes with no field left: whatever flowed from it is fed by nothing now, and stays all the same.
                space.setBlock(WALL, Blocks.AIR.defaultBlockState(), 3);
            }).thenExecuteAfter(60, () -> {
                int blocks = blocksOf(space, WALL, 5, coolant);
                helper.assertTrue(blocks == BASIN - 1, "with the field gone " + blocks + " of " + (BASIN - 1) + " flowing blocks are left");
                helper.assertTrue(HeldFluids.holds(space, beside), "a flowing block held still is not noted");
                generator(space, wall, Direction.EAST, GravityMode.PLANE);
            }).thenExecuteAfter(5, () -> helper.assertTrue(!HeldFluids.holds(space, beside), "the field's return woke no held block"))
                    .thenWaitUntil(() -> {
                        int blocks = blocksOf(space, WALL, 5, coolant);
                        helper.assertTrue(blocks == 0, "with the field back " + blocks + " flowing blocks with no source have not dried up");
                    }).thenExecute(() -> clear(space, WALL)).thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aPoolFlowsUnderAPointsPullFromAboveAndARandomTickWakesOneNothingNoted(GameTestHelper helper) {
        ModFluids.Entry slurry = ModFluids.BIO_NUTRIENT_SLURRY;
        BlockPos point = POINT.above(5);
        BlockPos lone = POINT.above(2);
        TestAreas.inLoadedArea(helper, POINT, 8, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            clear(space, POINT);
            basin(space, POINT);
            // A flowing block set with no tick of its own, as one loaded from a save has none.
            BlockState flowing = slurry.flowing().get().defaultFluidState().createLegacyBlock();
            space.getChunkAt(lone).getSection(space.getSectionIndex(lone.getY()))
                    .setBlockState(lone.getX() & 15, lone.getY() & 15, lone.getZ() & 15, flowing);
            FluidState there = space.getFluidState(lone);
            helper.assertTrue(there.isRandomlyTicking() && slurry.source().get().defaultFluidState().isRandomlyTicking(), "a poured block takes no random tick");
            there.randomTick(space, lone, space.random);
            helper.assertTrue(!space.getFluidTicks().hasScheduledTick(lone, there.getType()) && space.getFluidState(lone) == there,
                    "a random tick moved a flowing block in zero-G");
            generator(space, point, Direction.UP, GravityMode.POINT);
            helper.startSequence().thenWaitUntil(() -> {
                Vec3 pull = GravityFields.fieldsOnly(space, Vec3.atCenterOf(POINT));
                helper.assertTrue(pull.y > 0, "the point above pulls " + pull + ", not up");
            }).thenExecute(() -> {
                there.randomTick(space, lone, space.random);
                helper.assertTrue(space.getFluidTicks().hasScheduledTick(lone, there.getType()), "a random tick in a field woke nothing");
                space.setBlock(lone, Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(POINT, slurry.source().get().defaultFluidState().createLegacyBlock(), 3);
            }).thenWaitUntil(() -> {
                int blocks = blocksOf(space, POINT, 5, slurry);
                helper.assertTrue(blocks == BASIN, "under a point's pull from above the pool has " + blocks + " of " + BASIN + " blocks");
            }).thenExecute(() -> clear(space, POINT)).thenSucceed();
        });
    }
}
