package com.voidreclaimer.railgun;

import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import com.voidreclaimer.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;

/** Either end of a railgun: a crate's worth of slots, for funnels and pipes, and a Forge Energy buffer. */
public abstract class RailgunEnd extends BlockEntity implements MenuProvider {
    /** Slots in a crate: a chest's. */
    public static final int SLOTS = 27;
    private static final String ENERGY = "energy";

    private final SimpleContainer crate = new SimpleContainer(SLOTS) {
        @Override
        public boolean stillValid(Player player) {
            return Container.stillValidBlockEntity(RailgunEnd.this, player);
        }

        @Override
        public void setChanged() {
            super.setChanged();
            RailgunEnd.this.setChanged();
        }
    };
    private final IEnergyStorage energy = new Energy();
    private int stored;

    protected RailgunEnd(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public Container crate() {
        return crate;
    }

    /** The slots as funnels and pipes see them. */
    public abstract IItemHandler items();

    /** Forge Energy input; nothing can be taken out. */
    public IEnergyStorage energy() {
        return energy;
    }

    public int storedEnergy() {
        return stored;
    }

    public int energyCapacity() {
        return Config.RAILGUN_FE_BUFFER.get();
    }

    /** Spends {@code amount} of Forge Energy, if it has it. */
    protected boolean spend(int amount) {
        if (stored < amount) {
            return false;
        }
        stored -= amount;
        setChanged();
        return true;
    }

    /** Whether all of {@code stacks} would fit. */
    protected boolean fits(List<ItemStack> stacks) {
        SimpleContainer trial = new SimpleContainer(SLOTS);
        for (int slot = 0; slot < crate.getContainerSize(); slot++) {
            trial.setItem(slot, crate.getItem(slot).copy());
        }
        return stacks.stream().allMatch(stack -> trial.addItem(stack.copy()).isEmpty());
    }

    /** Adds {@code stack}, which has to fit. */
    protected void stow(ItemStack stack) {
        crate.addItem(stack);
    }

    /** Taken out of the world, it leaves what it held in a crate, because a stack on the floor despawns. */
    void spill(ServerLevel level) {
        List<net.minecraft.nbt.CompoundTag> stacks = takeAll(level);
        if (!stacks.isEmpty()) {
            Vec3 place = Optional.ofNullable(Ships.worldCentre(level, worldPosition)).orElse(Vec3.atCenterOf(worldPosition));
            CargoCrate.make(level, place, Vec3.ZERO, stacks, UUID.randomUUID(), null);
        }
    }

    /** Empties it, as saved tags. */
    protected List<net.minecraft.nbt.CompoundTag> takeAll(ServerLevel level) {
        List<net.minecraft.nbt.CompoundTag> stacks = new ArrayList<>();
        for (int slot = 0; slot < crate.getContainerSize(); slot++) {
            ItemStack stack = crate.removeItemNoUpdate(slot);
            if (!stack.isEmpty()) {
                stacks.add((net.minecraft.nbt.CompoundTag) stack.save(level.registryAccess()));
            }
        }
        crate.setChanged();
        return stacks;
    }

    /** How many of its slots hold something. */
    public int load() {
        int load = 0;
        for (int slot = 0; slot < crate.getContainerSize(); slot++) {
            load += crate.getItem(slot).isEmpty() ? 0 : 1;
        }
        return load;
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return ChestMenu.threeRows(id, inventory, crate);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(ENERGY, stored);
        ContainerHelper.saveAllItems(tag, crate.getItems(), registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stored = Math.max(0, tag.getInt(ENERGY));
        crate.clearContent();
        ContainerHelper.loadAllItems(tag, crate.getItems(), registries);
    }

    /** Takes energy up to its buffer. A shot or a catch spends it; nothing else gets it back out. */
    private final class Energy implements IEnergyStorage {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int taken = Math.max(0, Math.min(maxReceive, energyCapacity() - stored));
            if (!simulate && taken > 0) {
                stored += taken;
                setChanged();
            }
            return taken;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return stored;
        }

        @Override
        public int getMaxEnergyStored() {
            return energyCapacity();
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }
}
