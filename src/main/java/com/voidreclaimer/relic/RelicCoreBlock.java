package com.voidreclaimer.relic;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.api.relic.SalvagedWhole;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/** A wreck's memory, still in its housing. It has no item of its own: what comes out of it is a Data Core, and only the Salvage Tool takes one whole. */
public class RelicCoreBlock extends BaseEntityBlock implements SalvagedWhole {
    public static final MapCodec<RelicCoreBlock> CODEC = simpleCodec(RelicCoreBlock::new);

    public RelicCoreBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RelicCoreBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public ItemStack salvaged(@Nullable BlockEntity entity) {
        return holding(ModItems.DATA_CORE.get(), entity);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel server) {
            RelicBeacons.coreTaken(server, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** Anything but the Salvage Tool breaks it, a drill or a blast as much as a hand, and one shard of the memory survives. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(holding(ModItems.DATA_SHARD.get(), params.getOptionalParameter(LootContextParams.BLOCK_ENTITY)));
    }

    private static ItemStack holding(Item item, @Nullable BlockEntity entity) {
        ItemStack stack = new ItemStack(item);
        if (entity instanceof RelicCoreBlockEntity core && core.kind() != null) {
            stack.set(ModDataComponents.RELIC_KIND.get(), core.kind());
        }
        return stack;
    }
}
