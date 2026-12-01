package com.voidreclaimer.monolith;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** The Data Monolith: a beacon that calls survivors back to healed ground, and an archive of what happened there. See {@link Monoliths}. */
public class MonolithBlock extends BaseEntityBlock {
    public static final MapCodec<MonolithBlock> CODEC = simpleCodec(MonolithBlock::new);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public MonolithBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected MapCodec<MonolithBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Component refused = Monoliths.refusal(context.getLevel(), context.getClickedPos(), context.getPlayer());
        if (refused == null) {
            return defaultBlockState();
        }
        if (context.getPlayer() instanceof ServerPlayer player) {
            player.displayClientMessage(refused.copy().withStyle(ChatFormatting.GRAY), true);
            // The client can only guess at some of this, and it may have spent the item already.
            player.inventoryMenu.sendAllDataToRemote();
        }
        return null;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (level instanceof ServerLevel server && !old.is(this)) {
            Monoliths.note(server, new MonolithList.Entry(pos, false, false));
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        if (!state.is(replacement.getBlock())) {
            if (level instanceof ServerLevel server) {
                Monoliths.forget(server, pos);
            }
            if (level.getBlockEntity(pos) instanceof MonolithBlockEntity monolith) {
                if (!level.isClientSide) {
                    // What it kept as saved and can read now drops with its slots; what it can't read goes with its item (the loot table, L134).
                    monolith.dropKept(level);
                }
                for (int slot = 0; slot < MonolithBlockEntity.SLOTS; slot++) {
                    Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), monolith.tributes().getStackInSlot(slot));
                }
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), monolith.archive().getStackInSlot(0));
            }
        }
        super.onRemove(state, level, pos, replacement, moved);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MonolithBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.DATA_MONOLITH.get(), MonolithBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof MonolithBlockEntity monolith) {
            monolith.use(player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
