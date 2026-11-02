package com.voidreclaimer.railgun;

import com.voidreclaimer.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

/** The far end of a railgun: it holds what it catches in its slots until funnels and pipes take it out, and takes nothing in from them. */
public class RailgunCatcherBlockEntity extends RailgunEnd {
    private final IItemHandler items = new InvWrapper(crate()) {
        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return false;
        }
    };

    public RailgunCatcherBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RAILGUN_CATCHER.get(), pos, state);
    }

    @Override
    public IItemHandler items() {
        return items;
    }

    /** Takes a whole crate if it can: it needs its power and room for all of it, and what fits is never split off. */
    boolean take(java.util.List<ItemStack> stacks) {
        if (storedEnergy() < com.voidreclaimer.Config.RAILGUN_CATCH_FE.get() || !fits(stacks)) {
            return false;
        }
        spend(com.voidreclaimer.Config.RAILGUN_CATCH_FE.get());
        stacks.forEach(this::stow);
        return true;
    }

    /** Its name and how much power it has, for the top of its screen. */
    @Override
    public Component getDisplayName() {
        return Component.translatable("container.void_reclaimer.railgun.unlinked", getBlockState().getBlock().getName(), storedEnergy() * 100 / Math.max(1, energyCapacity()));
    }
}
