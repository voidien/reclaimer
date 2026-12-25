package com.voidreclaimer.shield;

import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import com.voidreclaimer.hull.ShapedBlock;
import com.voidreclaimer.monolith.MonolithList;
import com.voidreclaimer.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A pylon of the Climate Shield. Like a Data Monolith it stands as a ghost until its shape is filled, with this block in the middle of the base. A
 * shaft reaches it down a tunnel the shape leaves open on each side.
 */
public class PylonBlock extends HorizontalKineticBlock implements IBE<PylonBlockEntity> {
    public PylonBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Component refused = Pylons.refusal(context.getLevel(), context.getClickedPos(), context.getPlayer());
        if (refused == null) {
            return defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection());
        }
        if (context.getPlayer() instanceof ServerPlayer player) {
            player.displayClientMessage(refused.copy().withStyle(ChatFormatting.GRAY), true);
            player.inventoryMenu.sendAllDataToRemote();
        }
        return null;
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == getRotationAxis(state);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(HORIZONTAL_FACING).getAxis();
    }

    @Override
    public Class<PylonBlockEntity> getBlockEntityClass() {
        return PylonBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends PylonBlockEntity> getBlockEntityType() {
        return ModBlockEntities.SHIELD_PYLON.get();
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (level instanceof ServerLevel server && !old.is(this)) {
            Pylons.note(server, new MonolithList.Entry(pos, false, false));
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        if (!state.is(replacement.getBlock()) && level instanceof ServerLevel server) {
            Pylons.forget(server, pos);
        }
        super.onRemove(state, level, pos, replacement, moved);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (ShapedBlock.wrench(stack)) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION; // it turns the shaft's way, and reads nothing out
        }
        if (level.getBlockEntity(pos) instanceof PylonBlockEntity pylon && Pylons.feed(pylon, stack, player)) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof PylonBlockEntity pylon) {
            if (!Pylons.raiseBy((ServerLevel) level, player)) {
                player.displayClientMessage(pylon.readout(), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
