package com.voidreclaimer.railgun;

import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import com.voidreclaimer.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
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
public abstract class RailgunEnd extends BlockEntity implements MenuProvider, com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation,
        com.voidreclaimer.machine.MachineGoggles.Readout, net.minecraft.world.Clearable {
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
    /**
     * Saved stacks that can't be read whole (a mod gone), or had no room, as saved: written back, never launched (extensibility rule 9). Taken
     * out of the world, it sends them with the rest of the crate, as saved, in the crate it leaves.
     */
    private java.util.List<CompoundTag> kept = java.util.List.of();
    /** On a client, what the goggles show as the server said: the client has neither the crate nor the link. */
    private String stateSeen = "";
    private int loadSeen;
    private int energySeen;
    /** What the goggles said when the client last heard, see {@link com.voidreclaimer.machine.MachineGoggles#shown}. */
    private int shown;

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
        List<net.minecraft.nbt.CompoundTag> stacks = new ArrayList<>(takeAll(level));
        // A flight carries stacks as saved tags, so what it kept goes too, whole; the Slot a crate wrote is not a stack's.
        kept.forEach(entry -> {
            net.minecraft.nbt.CompoundTag stack = entry.copy();
            stack.remove("Slot");
            stacks.add(stack);
        });
        kept = java.util.List.of();
        if (!stacks.isEmpty()) {
            Vec3 place = Optional.ofNullable(Ships.worldCentre(level, worldPosition)).orElse(Vec3.atCenterOf(worldPosition));
            RailgunFlights.spill(level, worldPosition, place, stacks);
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

    /**
     * Empties its crate without spilling it. Sable calls this on the old block once it has copied it into a ship, or out of one, and then
     * removes the block: without it, the spill of a break would send a second copy of the crate (the Fabricator's review, 2026-11-04).
     */
    @Override
    public void clearContent() {
        crate.clearContent();
        kept = java.util.List.of();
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
        com.voidreclaimer.registry.SavedStacks.saveItems(tag, crate.getItems(), kept, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stored = Math.max(0, tag.getInt(ENERGY));
        crate.clearContent();
        kept = com.voidreclaimer.registry.SavedStacks.loadItems(tag, crate.getItems(), registries, "A Cargo Railgun's crate");
    }

    /** The goggles' word for what it is doing, the end of a {@code goggles.void_reclaimer} key: ready, or why not. Server side. */
    protected abstract String goggleState();

    /** Once a second, the client hears what the goggles show if that has changed. */
    void tellClients() {
        if (level instanceof ServerLevel server && level.getGameTime() % 20 == 0 && !com.voidreclaimer.ship.Ships.lingering(server, worldPosition)) {
            int now = com.voidreclaimer.machine.MachineGoggles.shown(this::addMachineLines);
            if (now != shown) {
                shown = now;
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return com.voidreclaimer.machine.MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    /** Ready or why not, then how full its crate is and its power. */
    @Override
    public void addMachineLines(List<Component> lines) {
        boolean client = level != null && level.isClientSide;
        String state = client ? stateSeen : goggleState();
        if (!state.isEmpty()) {
            com.voidreclaimer.machine.MachineGoggles.say(lines, state.endsWith(".ready") ? net.minecraft.ChatFormatting.AQUA : net.minecraft.ChatFormatting.GOLD, state);
        }
        com.voidreclaimer.machine.MachineGoggles.say(lines, net.minecraft.ChatFormatting.GRAY, "railgun.crate", client ? loadSeen : load(), SLOTS);
        com.voidreclaimer.machine.MachineGoggles.energy(lines, client ? energySeen : stored, energyCapacity());
    }

    /** Only what the goggles show, never the crate or the save: a client loads nothing else from it. */
    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.putString("state", goggleState());
        tag.putInt("load", load());
        tag.putInt("energy", stored);
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void handleUpdateTag(net.minecraft.nbt.CompoundTag tag, HolderLookup.Provider registries) {
        seen(tag);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection connection, net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket packet,
                             HolderLookup.Provider registries) {
        seen(packet.getTag());
    }

    private void seen(net.minecraft.nbt.CompoundTag tag) {
        stateSeen = tag.getString("state");
        loadSeen = tag.getInt("load");
        energySeen = tag.getInt("energy");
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
