package com.voidreclaimer.railgun;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import com.voidreclaimer.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

/** The far end of a railgun: it holds what it catches in its slots until funnels and pipes take it out, and takes nothing in from them. */
public class RailgunCatcherBlockEntity extends RailgunEnd {
    private static final String CAUGHT = "caught";
    /** More than can be waiting on a save at once. */
    private static final int MOST_REMEMBERED = 64;

    private final List<UUID> caught = new ArrayList<>();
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

    /**
     * Takes a whole crate if it can: it needs its power and room for all of it, and what fits is never split off. It remembers {@code id} with what it
     * caught, in the same chunk write, so a flight that arrives again after a crash finds it was caught and adds nothing.
     */
    boolean take(UUID id, List<ItemStack> stacks) {
        if (caught.contains(id)) {
            return true;
        }
        if (storedEnergy() < com.voidreclaimer.Config.RAILGUN_CATCH_FE.get() || !fits(stacks)) {
            return false;
        }
        spend(com.voidreclaimer.Config.RAILGUN_CATCH_FE.get());
        stacks.forEach(this::stow);
        caught.add(id);
        if (caught.size() > MOST_REMEMBERED) {
            caught.remove(0);
        }
        setChanged();
        return true;
    }

    @Override
    protected String goggleState() {
        if (storedEnergy() < com.voidreclaimer.Config.RAILGUN_CATCH_FE.get()) {
            return "catcher.no_energy";
        }
        return load() >= SLOTS ? "catcher.full" : "catcher.ready";
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag ids = new ListTag();
        caught.forEach(id -> ids.add(NbtUtils.createUUID(id)));
        tag.put(CAUGHT, ids);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        caught.clear();
        tag.getList(CAUGHT, Tag.TAG_INT_ARRAY).forEach(id -> caught.add(NbtUtils.loadUUID(id)));
    }

    /** Its name and how much power it has, for the top of its screen. */
    @Override
    public Component getDisplayName() {
        return Component.translatable("container.void_reclaimer.railgun.unlinked", getBlockState().getBlock().getName(), storedEnergy() * 100 / Math.max(1, energyCapacity()));
    }
}
