package com.voidreclaimer.dust;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * The Dust Tank: a block that holds dust outside any body ({@link DustTankBlockEntity}). A right-click with an empty hand stores all of
 * the body's dust that fits; sneaking with both hands empty (the game skips a block for a sneaking player holding anything), it takes back
 * all that fits in the body's reserve. With an item in hand the item does what it does, so a block can be placed against the tank. A
 * machine's fake player (a Deployer, a turtle) neither stores nor takes, since dust it took would go to a body nobody has. Broken, its dust
 * spills where it stood ({@link DustSpills}); moved whole by a Create contraption, it keeps it.
 */
public class DustTankBlock extends BaseEntityBlock {
    public static final MapCodec<DustTankBlock> CODEC = simpleCodec(DustTankBlock::new);

    public DustTankBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DustTankBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !movedByPiston && level instanceof ServerLevel server
                && level.getBlockEntity(pos) instanceof DustTankBlockEntity tank) {
            tank.spill(server);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** A player who breaks it hears how much it spilled ({@link DustTankBlockEntity#tellSpilled}); a machine's fake player doesn't. */
    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        BlockEntity before = level.getBlockEntity(pos);
        boolean removed = super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        if (removed && before instanceof DustTankBlockEntity tank && player instanceof ServerPlayer server && !(player instanceof FakePlayer)) {
            tank.tellSpilled(server);
        }
        return removed;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return stack.isEmpty() ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof FakePlayer) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof DustTankBlockEntity tank) {
            if (player.isShiftKeyDown()) {
                tank.giveTo(server);
            } else {
                tank.storeFrom(server);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
