package com.voidreclaimer.machine;

import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModDataMaps;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * The Steam Turbine (the owner's answers of 2026-11-08): it melts ice from its first slot (any item in the
 * {@code void_reclaimer:steam_water} data map, Raw Ice Shards and ice blocks built in) into a water tank, and burns fuel from its
 * second ({@code #void_reclaimer:heater_fuel}, Carbon Flakes) to boil it. While it boils it turns at {@code steamTurbineRpm} (64)
 * with {@code steamTurbineStress} (4,096 SU); {@link SteamRules} is the tick. Funnels and hoppers fill both slots.
 */
public class SteamTurbineBlockEntity extends GeneratingKineticBlockEntity implements MachineGoggles.Readout, HoldsItems,
        com.voidreclaimer.registry.KeepsUnread {
    public static final int ICE = 0;
    public static final int FUEL = 1;

    private final ItemStackHandler inventory = new ItemStackHandler(2) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == ICE ? waterOf(stack) > 0 : slot == FUEL && HeaterBlockEntity.isFuel(stack);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private int water;
    private int burning;
    private boolean running;
    /**
     * The inventory's saved stacks it can't read whole (a gone mod's item or component), kept as saved, each with its slot, and written back
     * after the inventory's own, never dropped (extensibility rule 9, n1201a-x-machine-unread). Never sent to a client. Its ice and fuel slots
     * keep their places: a stack saved for a slot it can't have is kept, not moved into the other.
     */
    private java.util.List<CompoundTag> keptInventory = java.util.List.of();
    /** The key its inventory is saved under, and what it kept as saved there is carried under (L134). */
    private static final String INVENTORY = "inventory";
    /** What the goggles said when the client last heard, see {@link MachineGoggles#shown}. */
    private int shown;

    public SteamTurbineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_TURBINE.get(), pos, state);
    }

    /** The water one of {@code stack}'s items melts to, in mB, from the {@code steam_water} data map; 0 for what isn't ice. */
    public static int waterOf(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        Integer mb = stack.getItemHolder().getData(ModDataMaps.STEAM_WATER);
        return mb == null ? 0 : Math.max(0, mb);
    }

    @Override
    public ItemStackHandler inventory() {
        return inventory;
    }

    /** Emptied without a drop (Sable copies it into a ship and clears the old one: the copy has it all), it keeps nothing as saved either. */
    @Override
    public void clearContent() {
        HoldsItems.super.clearContent();
        keptInventory = java.util.List.of();
    }

    /** Its one list, under the key its inventory is saved by: the entries it can't read, each with its slot, as the inventory saves them. */
    @Override
    public java.util.List<com.voidreclaimer.registry.KeepsUnread.KeptList> keptLists() {
        return java.util.List.of(new com.voidreclaimer.registry.KeepsUnread.KeptList(INVENTORY, entry -> entry, () -> keptInventory, list -> keptInventory = list));
    }

    /** As it breaks: drops what it kept as saved that can be read now, as its slots drop; the rest stays for its item (L134). */
    @Override
    public void dropKeptAsItBreaks(net.minecraft.world.level.Level level) {
        keptInventory = com.voidreclaimer.registry.SavedStacks.dropKept(level, worldPosition, keptInventory, entry -> entry, "A Steam Turbine");
    }

    /** What it kept and can't read goes with its item, whole (L134): its loot table copies {@code kept_unread}. */
    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        com.voidreclaimer.registry.SavedStacks.carryUnread(components, this, components(), level == null ? null : level.registryAccess());
    }

    /** Set down from the item of a broken turbine, it keeps again what that one could not read (L134). */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        com.voidreclaimer.registry.SavedStacks.keepCarried(input.get(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get()), this);
    }

    /** What funnels and hoppers see: they can put ice and fuel in, but take nothing out. */
    public net.neoforged.neoforge.items.IItemHandler insertOnly() {
        return insertOnly;
    }

    private final net.neoforged.neoforge.items.IItemHandler insertOnly = new net.neoforged.neoforge.items.IItemHandler() {
        @Override
        public int getSlots() {
            return inventory.getSlots();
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
            return inventory.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return inventory.isItemValid(slot, stack);
        }
    };

    public int water() {
        return water;
    }

    public int waterCapacity() {
        return Config.STEAM_TURBINE_TANK.get();
    }

    /** Ticks left on the piece of fuel burning now. */
    public int burningTicks() {
        return burning;
    }

    public boolean running() {
        return running;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) {
            return;
        }
        SteamRules.Tick tick = SteamRules.step(water, waterCapacity(), burning, waterOf(inventory.getStackInSlot(ICE)),
                !inventory.getStackInSlot(FUEL).isEmpty(), Config.STEAM_TURBINE_WATER.get(), Config.STEAM_TURBINE_FUEL_TICKS.get());
        if (tick.tookIce()) {
            inventory.extractItem(ICE, 1, false);
        }
        if (tick.tookFuel()) {
            inventory.extractItem(FUEL, 1, false);
        }
        if (tick.water() != water || tick.burning() != burning) {
            water = tick.water();
            burning = tick.burning();
            setChanged();
        }
        boolean on = tick.running() && Config.isEnabled("steamTurbine");
        if (on != running) {
            running = on;
            updateGeneratedRotation();
            sendData();
        }
    }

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
    public boolean addToGoggleTooltip(java.util.List<Component> tooltip, boolean sneaking) {
        return MachineGoggles.goggles(tooltip, super.addToGoggleTooltip(tooltip, sneaking), getBlockState().getBlock().getName(), this);
    }

    /** What the goggles add under Create's capacity: the water, the fuel, and why it stands still. */
    @Override
    public void addMachineLines(java.util.List<Component> tooltip) {
        MachineGoggles.say(tooltip, ChatFormatting.GRAY, "steam_turbine.water", water, waterCapacity());
        MachineGoggles.say(tooltip, ChatFormatting.GRAY, "steam_turbine.fuel", inventory.getStackInSlot(FUEL).getCount(), burning / 20);
        if (!running) {
            boolean dry = water < Config.STEAM_TURBINE_WATER.get();
            MachineGoggles.say(tooltip, ChatFormatting.GOLD, dry ? "steam_turbine.dry" : "steam_turbine.no_fuel");
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        // A client is sent the slots alone, never what they kept as saved.
        tag.put(INVENTORY, com.voidreclaimer.registry.SavedStacks.saveHandler(inventory, clientPacket ? java.util.List.of() : keptInventory, registries));
        tag.putInt("water", water);
        tag.putInt("burning", burning);
        tag.putBoolean("running", running);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        // Read strictly: a stack that can't be read whole is kept as saved and written back, never dropped (extensibility rule 9). A client
        // is sent the slots alone, so only a save sets what it keeps.
        java.util.List<CompoundTag> kept = com.voidreclaimer.registry.SavedStacks.loadHandler(tag.getCompound(INVENTORY), inventory, registries, "A Steam Turbine's slots", false);
        if (!clientPacket) {
            keptInventory = kept;
        }
        water = Math.max(0, tag.getInt("water"));
        burning = Math.max(0, tag.getInt("burning"));
        running = tag.getBoolean("running");
    }

    @Override
    public float getGeneratedSpeed() {
        return running ? Config.STEAM_TURBINE_RPM.get() : 0f;
    }

    /** Stress per RPM, so the network gets {@code steamTurbineStress} SU while it turns. */
    @Override
    public float calculateAddedStressCapacity() {
        float perRpm = running ? (float) (Config.STEAM_TURBINE_STRESS.get() / Config.STEAM_TURBINE_RPM.get()) : 0f;
        this.lastCapacityProvided = perRpm;
        return perRpm;
    }
}
