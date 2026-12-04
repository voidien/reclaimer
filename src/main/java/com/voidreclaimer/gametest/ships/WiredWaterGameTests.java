package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.WiredConduitBlock;
import com.voidreclaimer.hull.WiredPlateBlock;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The wired hull plate and the wired conduit can be waterlogged (the owner's answer of 2026-11-14, the CC track's list: "become waterloggable"). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class WiredWaterGameTests {
    /** The state a player would place {@code block} in at {@code pos}, as the block itself decides it. */
    private static BlockState placed(ServerLevel level, BlockPos pos, net.minecraft.world.level.block.Block block, ItemStack item) {
        BlockPlaceContext context = new BlockPlaceContext(level, null, InteractionHand.MAIN_HAND, item,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        return block.getStateForPlacement(context);
    }

    /**
     * A plate or a conduit placed into water holds that water (so it is not a hole in a flooded hull) and one placed in air does not; its
     * fluid is a water source only then; a waterlogged conduit still grows an arm toward a wired neighbour; and breaking it leaves the
     * water to flow in. Both kinds, since the conduit has a placement state of its own.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void wiredBlocksCanBeWaterlogged(GameTestHelper helper) {
        BlockPos pos = new BlockPos(609_300, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ItemStack plateItem = new ItemStack(ModItems.WIRED_HULL_PLATE.get());
            ItemStack conduitItem = new ItemStack(ModItems.WIRED_CONDUIT.get());
            // In air.
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(!placed(level, pos, ModBlocks.WIRED_HULL_PLATE.get(), plateItem).getValue(WiredPlateBlock.WATERLOGGED), "a plate placed in air is waterlogged");
            helper.assertTrue(!placed(level, pos, ModBlocks.WIRED_CONDUIT.get(), conduitItem).getValue(WiredPlateBlock.WATERLOGGED), "a conduit placed in air is waterlogged");
            // In a water source.
            level.setBlock(pos, Blocks.WATER.defaultBlockState(), 3);
            BlockState plate = placed(level, pos, ModBlocks.WIRED_HULL_PLATE.get(), plateItem);
            BlockState conduit = placed(level, pos, ModBlocks.WIRED_CONDUIT.get(), conduitItem);
            helper.assertTrue(plate.getValue(WiredPlateBlock.WATERLOGGED), "a plate placed in water is not waterlogged");
            helper.assertTrue(conduit.getValue(WiredPlateBlock.WATERLOGGED), "a conduit placed in water is not waterlogged");

            level.setBlock(pos, conduit, 3);
            helper.assertTrue(level.getFluidState(pos).isSource() && level.getFluidState(pos).getType() == net.minecraft.world.level.material.Fluids.WATER,
                    "a waterlogged conduit holds a water source: " + level.getFluidState(pos));
            // A wired neighbour still gives it an arm, wet or dry.
            level.setBlock(pos.east(), ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState(), 3);
            BlockState wet = level.getBlockState(pos);
            helper.assertTrue(wet.getValue(WiredPlateBlock.WATERLOGGED) && wet.getValue(WiredConduitBlock.side(Direction.EAST)),
                    "a waterlogged conduit lost its arm or its water: " + wet);
            level.setBlock(pos.west(), ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState(), 3);
            helper.assertTrue(level.getBlockState(pos).getValue(WiredConduitBlock.side(Direction.WEST)) && level.getBlockState(pos).getValue(WiredPlateBlock.WATERLOGGED),
                    "the second arm: " + level.getBlockState(pos));
            // Not waterlogged, no fluid.
            level.setBlock(pos.above(2), ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState(), 3);
            helper.assertTrue(level.getFluidState(pos.above(2)).isEmpty(), "a dry plate has a fluid: " + level.getFluidState(pos.above(2)));

            for (BlockPos clear : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 3, 1))) {
                level.setBlock(clear, Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }
}
