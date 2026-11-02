package com.voidreclaimer.probe;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModTags;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.ItemStackHandler;

/** What a Probe Launcher holds and knows: one payload, a stack of casings, its coils, its Forge Energy, and where it is aimed. */
public class ProbeLauncherBlockEntity extends KineticBlockEntity implements MenuProvider {
    public static final int COIL_SLOTS = 12;
    private static final String PAYLOAD = "payload";
    private static final String CASINGS = "casings";
    private static final String COILS = "coils";
    private static final String ENERGY = "energy";
    private static final String TARGET = "target";

    private final ItemStackHandler payload = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.is(ModTags.PROBE_PAYLOADS);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final ItemStackHandler casings = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.is(ModTags.PROBE_CASINGS);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final ItemStackHandler coils = new ItemStackHandler(COIL_SLOTS) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.is(ModTags.LAUNCHER_COILS);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final IEnergyStorage energy = new Buffer();
    private int stored;
    @Nullable
    private BlockPos target;
    private final ContainerData menuData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case ProbeMenu.ENERGY_PERCENT -> stored * 100 / Math.max(1, energyCapacity());
                case ProbeMenu.SPEED -> Math.round(Math.abs(getSpeed()));
                case ProbeMenu.RANGE -> (int) range();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return ProbeMenu.DATA;
        }
    };

    public ProbeLauncherBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public ProbeLauncherBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntities.PROBE_LAUNCHER.get(), pos, state);
    }

    public ItemStackHandler payload() {
        return payload;
    }

    public ItemStackHandler casings() {
        return casings;
    }

    public ItemStackHandler coils() {
        return coils;
    }

    public IEnergyStorage energy() {
        return energy;
    }

    public int energyCapacity() {
        return Config.PROBE_FE_BUFFER.get();
    }

    public int storedEnergy() {
        return stored;
    }

    /** How many coils are fitted. */
    public int coilCount() {
        int count = 0;
        for (int slot = 0; slot < coils.getSlots(); slot++) {
            count += coils.getStackInSlot(slot).isEmpty() ? 0 : 1;
        }
        return count;
    }

    /** How far it fires now, in blocks. */
    public double range() {
        return ProbeMath.range(coilCount(), Config.PROBE_BASE_RANGE.get(), Config.PROBE_RANGE_PER_COIL.get());
    }

    /** Where it is aimed, or null. */
    @Nullable
    public BlockPos target() {
        return target;
    }

    public void setTarget(@Nullable BlockPos target) {
        this.target = target;
        setChanged();
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new ProbeMenu(id, inventory, payload, casings, coils, menuData, worldPosition);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt(ENERGY, stored);
        tag.put(PAYLOAD, payload.serializeNBT(registries));
        tag.put(CASINGS, casings.serializeNBT(registries));
        tag.put(COILS, coils.serializeNBT(registries));
        if (target != null) {
            tag.put(TARGET, NbtUtils.writeBlockPos(target));
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        stored = Math.max(0, tag.getInt(ENERGY));
        if (tag.contains(PAYLOAD)) {
            payload.deserializeNBT(registries, tag.getCompound(PAYLOAD));
        }
        if (tag.contains(CASINGS)) {
            casings.deserializeNBT(registries, tag.getCompound(CASINGS));
        }
        if (tag.contains(COILS)) {
            coils.deserializeNBT(registries, tag.getCompound(COILS));
        }
        target = NbtUtils.readBlockPos(tag, TARGET).orElse(null);
    }

    /** Takes energy up to its buffer. A shot spends it; nothing else gets it back out. */
    private final class Buffer implements IEnergyStorage {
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
