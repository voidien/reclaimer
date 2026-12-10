package com.voidreclaimer.machine;

import com.voidreclaimer.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * The Payload Chamber holds the payloads waiting for the Mass Driver below it. Belts, funnels, arms and hoppers insert
 * (payload items only); only the driver takes them out.
 */
public class PayloadChamberBlockEntity extends BlockEntity
        implements net.minecraft.world.Clearable, com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, MachineGoggles.Readout,
        com.voidreclaimer.registry.KeepsUnread {
    public static final int SLOTS = 2;
    public static final int SLOT_LIMIT = 16;

    private final ItemStackHandler inventory = new ItemStackHandler(SLOTS) {
        @Override
        public int getSlotLimit(int slot) {
            return SLOT_LIMIT;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return MassDriver.isPayload(stack);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            // The goggles show what it holds, which a client has only when it is sent: every change is one, as the Heater's are.
            if (level != null && !level.isClientSide) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            }
        }
    };
    /**
     * The inventory's saved stacks it can't read whole (a gone mod's item or component), kept as saved, each with its slot, and written back
     * after the inventory's own, never dropped (extensibility rule 9, n1201a-x-machine-unread). Never sent to a client.
     */
    private java.util.List<CompoundTag> keptInventory = java.util.List.of();
    /** The key its inventory is saved under, and what it kept as saved there is carried under (L134). */
    private static final String INVENTORY = "inventory";
    private final IItemHandler handler = new Handler();

    public PayloadChamberBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PAYLOAD_CHAMBER.get(), pos, state);
    }

    /** What automation sees: payloads go in, nothing comes out. */
    public IItemHandler items() {
        return handler;
    }

    /** The raw inventory, for the driver, tests and drops. */
    public ItemStackHandler inventory() {
        return inventory;
    }

    /**
     * Empties it without dropping anything. Sable calls this on the old block once it has copied it into a ship, or out of one, and then
     * removes the block: without it, the drops of a break would come as well as the copy (the Fabricator's review, 2026-11-04).
     */
    @Override
    public void clearContent() {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            inventory.setStackInSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
        }
        // The copy has what it kept as saved too.
        keptInventory = java.util.List.of();
    }

    /** Its one list, under the key its inventory is saved by: the entries it can't read, each with its slot, as the inventory saves them. */
    @Override
    public java.util.List<com.voidreclaimer.registry.KeepsUnread.KeptList> keptLists() {
        return java.util.List.of(new com.voidreclaimer.registry.KeepsUnread.KeptList(INVENTORY, entry -> entry, () -> keptInventory, list -> keptInventory = list));
    }

    /** As it breaks: drops what it kept as saved that can be read now, as its payloads drop; the rest stays for its item (L134). */
    void dropKept(net.minecraft.world.level.Level level) {
        keptInventory = com.voidreclaimer.registry.SavedStacks.dropKept(level, worldPosition, keptInventory, entry -> entry, "A Payload Chamber");
    }

    /** What it kept and can't read goes with its item, whole (L134): its loot table copies {@code kept_unread}. */
    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        com.voidreclaimer.registry.SavedStacks.carryUnread(components, this, components(), level == null ? null : level.registryAccess());
    }

    /** Set down from the item of a broken chamber, it keeps again what that one could not read (L134). */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        com.voidreclaimer.registry.SavedStacks.keepCarried(input.get(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get()), this);
    }

    /** The first slot that holds a payload, or -1. */
    public int firstPayloadSlot() {
        for (int i = 0; i < SLOTS; i++) {
            if (!inventory.getStackInSlot(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    /** Create's goggles: that it is inert, what it holds and that only breaking it takes that out, in the lines of {@link #addMachineLines}. */
    @Override
    public boolean addToGoggleTooltip(java.util.List<net.minecraft.network.chat.Component> tooltip, boolean sneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    @Override
    public void addMachineLines(java.util.List<net.minecraft.network.chat.Component> lines) {
        LegacyGoggles.inert(lines);
        boolean holding = false;
        for (int slot = 0; slot < SLOTS; slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            MachineGoggles.items(lines, stack);
            holding |= !stack.isEmpty();
        }
        LegacyGoggles.stuck(lines, holding);
    }

    /** The client gets what the goggles show: the payloads held, and never what it kept as saved. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        tag.put(INVENTORY, inventory.serializeNBT(registries));
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(INVENTORY, com.voidreclaimer.registry.SavedStacks.saveHandler(inventory, keptInventory, registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        // Read strictly: a stack that can't be read whole is kept as saved and written back, never dropped (extensibility rule 9). What a
        // client is sent holds none, so a client keeps none.
        keptInventory = com.voidreclaimer.registry.SavedStacks.loadHandler(tag.getCompound(INVENTORY), inventory, registries, "A Payload Chamber's payloads");
    }

    private final class Handler implements IItemHandler {
        @Override
        public int getSlots() {
            return SLOTS;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return inventory.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return inventory.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return SLOT_LIMIT;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return inventory.isItemValid(slot, stack);
        }
    }
}
