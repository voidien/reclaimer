package com.voidreclaimer.railgun;

import com.mojang.serialization.MapCodec;
import java.util.function.BiFunction;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Either end of a railgun, which differ only in their block entity. A right-click opens its slots. */
public class RailgunBlock extends BaseEntityBlock {
    private final BiFunction<BlockPos, BlockState, RailgunEnd> end;

    public RailgunBlock(Properties properties, BiFunction<BlockPos, BlockState, RailgunEnd> end) {
        super(properties);
        this.end = end;
    }

    @Override
    protected MapCodec<RailgunBlock> codec() {
        return simpleCodec(properties -> new RailgunBlock(properties, end));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return end.apply(pos, state);
    }

    /** The server's only tick of either end: telling clients what the goggles show. */
    @Nullable
    @Override
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                                                         net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        return level.isClientSide ? null : (tickLevel, pos, tickState, entity) -> {
            if (entity instanceof RailgunEnd end) {
                end.tellClients();
            }
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof RailgunEnd rail) {
            player.openMenu(rail);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        if (!state.is(replacement.getBlock()) && level instanceof net.minecraft.server.level.ServerLevel server && level.getBlockEntity(pos) instanceof RailgunEnd rail) {
            rail.spill(server);
        }
        super.onRemove(state, level, pos, replacement, moved);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, net.minecraft.world.level.block.Block block, BlockPos from, boolean moved) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof CargoRailgunBlockEntity gun) {
            gun.signal(level.hasNeighborSignal(pos));
        }
    }
}
