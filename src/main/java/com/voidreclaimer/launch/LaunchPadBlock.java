package com.voidreclaimer.launch;

import com.voidreclaimer.machine.MassDriver;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The invisible, solid block that fills a launch complex's pad while it is assembled, so the drawn pad can be walked on.
 * Placed and removed by {@link LaunchComplex}; it drops nothing and has no item.
 *
 * <p>A payload clicked on it loads the complex's controller, as a click on the controller does (the owner's yes of 2026-11-23, row
 * n1123c-pad-click-loads): the controller is one block of 225 and the drawn pad hides it, and the pad is what a player sees. Any
 * other item is left alone, and so is a sneaking click: the game does not ask a block about a click made sneaking with an item in the
 * hand.
 */
public class LaunchPadBlock extends Block {
    public LaunchPadBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!MassDriver.isPayload(stack)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            LaunchControllerBlockEntity controller = LaunchComplex.controllerOf(level, pos);
            if (controller == null) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
            LaunchControllerBlock.load(controller, stack, player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
}
