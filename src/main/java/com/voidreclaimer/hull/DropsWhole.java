package com.voidreclaimer.hull;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * A block entity whose block drops with what it holds also where a Create contraption stops at a block it can't break, as bedrock is: Create drops the block
 * alone there ({@code mixin/CreateContraptionDropsMixin}).
 */
public interface DropsWhole {
    /** Takes what it carried when the contraption stopped, slot by slot, for one the contraption itself used on the way: what it was saved with is older. */
    default void carried(IItemHandler carried) {
    }

    /** Hands over what falls beside the block's own item, as the block's removal would drop it. */
    default void dropBeside(Consumer<ItemStack> drops) {
    }

    /** The block entity that rode as {@code saved}, in no level, so that nothing it does touches the block that stands there; null for any other block's. */
    @Nullable
    static BlockEntity read(BlockState state, BlockPos pos, @Nullable CompoundTag saved, HolderLookup.Provider registries) {
        if (saved == null || !(state.getBlock() instanceof EntityBlock block) || !(block.newBlockEntity(pos, state) instanceof DropsWhole made)) {
            return null;
        }
        BlockEntity rode = (BlockEntity) made;
        rode.loadWithComponents(saved, registries);
        return rode;
    }
}
