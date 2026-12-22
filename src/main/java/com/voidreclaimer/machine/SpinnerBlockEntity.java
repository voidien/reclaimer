package com.voidreclaimer.machine;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * The Spinner: spun by a shaft, it draws High-Purity Graphite from its input slot and spins it into Carbon Thread in its
 * output slot. Hoppers, funnels, belts and a player's hand ({@link HandFed}) see {@link #items()}: graphite goes in, thread comes out.
 */
public class SpinnerBlockEntity extends KineticBlockEntity implements MachineGoggles.Readout, HoldsItems, HandFed,
        com.voidreclaimer.registry.KeepsUnread {
    /** What the goggles said when a client last heard, see {@link MachineGoggles#shown}. */
    private int shown;
    private static final int INPUT = 0;
    private static final int OUTPUT = 1;

    private final ItemStackHandler inventory = new ItemStackHandler(2);
    /**
     * The inventory's saved stacks it can't read whole (a gone mod's item or component), kept as saved, each with its slot, and written back
     * after the inventory's own, never dropped (extensibility rule 9, n1201a-x-machine-unread). Never sent to a client. Its input and output
     * keep their places: a stack saved for a slot it can't have is kept, not moved into the other.
     */
    private java.util.List<CompoundTag> keptInventory = java.util.List.of();
    /** The key its inventory is saved under, and what it kept as saved there is carried under (L134). */
    private static final String INVENTORY = "inventory";
    private final IItemHandler handler = new Handler();
    private float progress;

    public SpinnerBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public SpinnerBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntities.SPINNER.get(), pos, state);
    }

    /** Progress toward the next thread, 0 to 1 (the share of the configured cycle done). */
    public float progress() {
        int cycle = Config.MACHINE_CYCLE_TICKS.get();
        return cycle <= 0 ? 0f : Math.min(1f, Math.max(0f, progress / cycle));
    }

    /** What automation and a hand see: graphite goes in, thread comes out. */
    @Override
    public IItemHandler items() {
        return handler;
    }

    /** The raw inventory (slot 0 input, slot 1 output), for tests and drops. */
    @Override
    public ItemStackHandler inventory() {
        return inventory;
    }

    /** Its one list, under the key its inventory is saved by: the entries it can't read, each with its slot, as the inventory saves them. */
    @Override
    public java.util.List<com.voidreclaimer.registry.KeepsUnread.KeptList> keptLists() {
        return java.util.List.of(new com.voidreclaimer.registry.KeepsUnread.KeptList(INVENTORY, entry -> entry, () -> keptInventory, list -> keptInventory = list));
    }

    /** As it breaks: drops what it kept as saved that can be read now, as its slots drop; the rest stays for its item (L134). */
    @Override
    public void dropKeptAsItBreaks(net.minecraft.world.level.Level level) {
        keptInventory = com.voidreclaimer.registry.SavedStacks.dropKept(level, worldPosition, keptInventory, entry -> entry, "A Spinner");
    }

    /** What it kept and can't read goes with its item, whole (L134): its loot table copies {@code kept_unread}. */
    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        com.voidreclaimer.registry.SavedStacks.carryUnread(components, this, components(), level == null ? null : level.registryAccess());
    }

    /** Set down from the item of a broken Spinner, it keeps again what that one could not read (L134). */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        com.voidreclaimer.registry.SavedStacks.keepCarried(input.get(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get()), this);
    }

    private static ItemStack thread(int count) {
        return new ItemStack(ModMaterials.CARBON_THREAD.get(), count);
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide || stopped() != null) {
            return;
        }
        int threads = Config.SPINNER_THREADS.get();
        progress += MachineMath.progressPerTick(getSpeed(), Config.MACHINE_MIN_RPM.get());
        if (progress >= Config.MACHINE_CYCLE_TICKS.get()) {
            progress -= Config.MACHINE_CYCLE_TICKS.get();
            inventory.extractItem(INPUT, 1, false);
            inventory.insertItem(OUTPUT, thread(threads), false);
            setChanged();
        }
    }

    /** Why it stands still, as the end of its goggle line's key, or null while it spins: the tick and the goggles ask this alike. */
    @javax.annotation.Nullable
    private String stopped() {
        if (!Config.isEnabled("spinner")) {
            return "thruster.off";
        }
        if (!MachineMath.runs(getSpeed(), Config.MACHINE_MIN_RPM.get())) {
            return "machine.slow";
        }
        if (!inventory.getStackInSlot(INPUT).is(ModMaterials.HIGH_PURITY_GRAPHITE.get())) {
            return "spinner.no_graphite";
        }
        ItemStack output = inventory.getStackInSlot(OUTPUT);
        boolean room = output.isEmpty() || output.is(ModMaterials.CARBON_THREAD.get()) && output.getCount() + Config.SPINNER_THREADS.get() <= output.getMaxStackSize();
        return room ? null : "spinner.full";
    }

    /** What a client knows of this machine is what the goggles show, so it hears when that changes, about twice a second at most. */
    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level != null && !level.isClientSide) {
            int now = MachineGoggles.shown(this::addMachineLines);
            if (now != shown) {
                shown = now;
                sendData();
            }
        }
    }

    @Override
    public boolean addToGoggleTooltip(java.util.List<net.minecraft.network.chat.Component> tooltip, boolean sneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, super.addToGoggleTooltip(tooltip, sneaking), getBlockState().getBlock().getName(), this);
    }

    /** What this machine adds to the goggles, see {@link ElectrolyzerBlockEntity#addMachineLines}. */
    @Override
    public void addMachineLines(java.util.List<net.minecraft.network.chat.Component> tooltip) {
        MachineGoggles.progress(tooltip, progress());
        MachineGoggles.stopped(tooltip, stopped());
        MachineGoggles.items(tooltip, inventory.getStackInSlot(INPUT));
        MachineGoggles.items(tooltip, inventory.getStackInSlot(OUTPUT));
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        // A client is sent the slots alone, never what they kept as saved.
        tag.put(INVENTORY, com.voidreclaimer.registry.SavedStacks.saveHandler(inventory, clientPacket ? java.util.List.of() : keptInventory, registries));
        tag.putFloat("progress", progress);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        // Read strictly: a stack that can't be read whole is kept as saved and written back, never dropped (extensibility rule 9). A client
        // is sent the slots alone, so only a save sets what it keeps.
        java.util.List<CompoundTag> kept = com.voidreclaimer.registry.SavedStacks.loadHandler(tag.getCompound(INVENTORY), inventory, registries, "A Spinner's slots", false);
        if (!clientPacket) {
            keptInventory = kept;
        }
        progress = tag.getFloat("progress");
    }

    /** Slot 0 takes graphite only and can't be taken from; slot 1 gives thread only and can't be filled. */
    private final class Handler implements IItemHandler {
        @Override
        public int getSlots() {
            return 2;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return inventory.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return slot == INPUT && isItemValid(slot, stack) ? inventory.insertItem(INPUT, stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot == OUTPUT ? inventory.extractItem(OUTPUT, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return inventory.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == INPUT && stack.is(ModMaterials.HIGH_PURITY_GRAPHITE.get());
        }
    }
}
