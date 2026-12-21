package com.voidreclaimer.station;

import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.SavedStacks;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The heart of a station: a name (the item's custom name when placed, or set through CC), a shared chest that grows with
 * the station ({@link #chestSlots}, shown a page at a time by {@link StationCoreMenu}), and the owner who placed it. Built into a Sable hull it makes that hull a station: assembled
 * and disassembled from here (see {@link StationAssembly}), listed and marked on the HUD ({@link Stations}), a faster
 * Replicator nearby, and a respawn point that moves with it when a Backup Core is aboard.
 */
public class StationCoreBlockEntity extends BaseContainerBlockEntity implements StationHeart, com.voidreclaimer.api.control.NamedBlock, PagedChestMenu.Host, com.voidreclaimer.api.link.FarScreenHost,
        com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, com.voidreclaimer.machine.MachineGoggles.Readout, com.voidreclaimer.registry.KeepsUnread {
    /**
     * The most slots the chest can ever have; how many are open is {@link #chestSlots}. Every slot is always there, so nothing is
     * lost when the station shrinks or the config changes: a closed slot takes nothing in, and gives up what it holds. (The owner's
     * note of 2026-11-12: "cap at 512".)
     */
    public static final int SLOTS = 512;
    /**
     * The most slots a container's own save holds: it writes the slot as one byte, and the item's container component stops there
     * too. Slots below this are saved as a plain container saves them, so a save from before loads; the rest go under {@link #MORE_ITEMS}.
     */
    static final int PLAIN_SLOTS = 256;
    /** The saved list of the slots from {@link #PLAIN_SLOTS} on: each entry a {@code slot} (an int) and its {@code item}. */
    static final String MORE_ITEMS = "more_items";
    public static final String DEFAULT_NAME_KEY = "container.void_reclaimer.station";
    /** With {@code .before} or {@code .after}: an unnamed station's name round its word. */
    public static final String WORD_NAME_KEY = "station.void_reclaimer.name.station";

    private NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    /** Saved slots that can't be read whole (a mod gone), as saved, plain slots' and later slots' apart: written back where they came from. */
    private java.util.List<CompoundTag> keptPlain = java.util.List.of();
    private java.util.List<CompoundTag> keptMore = java.util.List.of();
    private UUID id = UUID.randomUUID();
    @Nullable
    private UUID owner;
    /** The players the owner shared the station's HUD marker with. */
    private final StationShares shares = new StationShares();
    /** The station's own name; empty means the default. Set from the item's custom name when placed, or by CC. */
    private String stationName = "";
    private final StationGoggles goggles = new StationGoggles();
    /** The chest as hoppers, Helper Drones and its screen see it: it asks {@link #canPlaceItem}, so closed slots take nothing. */
    private final net.neoforged.neoforge.items.wrapper.InvWrapper chest = new net.neoforged.neoforge.items.wrapper.InvWrapper(this);
    private final OpenSlots open = new OpenSlots();
    /** Set while the item's components are collected: see {@link #collectImplicitComponents}. */
    private boolean collecting;

    public StationCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STATION_CORE.get(), pos, state);
    }

    @Override
    public UUID id() {
        return id;
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    @Override
    public java.util.List<UUID> sharedWith() {
        return owner == null ? java.util.List.of() : shares.players();
    }

    @Override
    public boolean share(UUID player, boolean on) {
        if (owner == null || on && player.equals(owner) || !shares.set(player, on)) {
            return false;
        }
        setChanged();
        return true;
    }

    public void setOwner(@Nullable UUID owner) {
        // A new builder starts with no list: a copy of another player's station is not shared with that player's friends.
        if (!java.util.Objects.equals(owner, this.owner)) {
            shares.load(new net.minecraft.nbt.CompoundTag());
        }
        this.owner = owner;
        setChanged();
    }

    @Override
    public String stationName() {
        return stationName.isBlank() ? StationNames.unnamed(level, id, WORD_NAME_KEY, DEFAULT_NAME_KEY) : stationName;
    }

    public void setStationName(String name) {
        this.stationName = name.strip();
        setChanged();
    }

    /** The station's name ({@link com.voidreclaimer.api.control.NamedBlock}): its own, or its default. */
    @Override
    public String name() {
        return stationName();
    }

    /** Renames the station ({@link com.voidreclaimer.api.control.NamedBlock}); {@code BlockNames} has cleaned it, and empty restores the default. */
    @Override
    public void setName(String name) {
        setStationName(name);
    }

    @Override
    public int maxBlocks() {
        return com.voidreclaimer.Config.STATION_MAX_BLOCKS.get();
    }

    @Override
    public double replicatorSpeed() {
        return com.voidreclaimer.Config.STATION_REPLICATOR_SPEED.get();
    }

    /** Every slot of the chest, open or closed: slots from {@link #chestSlots} on are closed. */
    @Override
    public net.neoforged.neoforge.items.wrapper.InvWrapper chest() {
        return chest;
    }

    /**
     * How many of the chest's slots are open (the owner's answer of 2026-11-12): it grows with the station, a slot for each
     * {@code station.coreChestBlocksPerSlot} blocks (the block count is read at most once in ten seconds, and the answer worked out once a tick).
     */
    @Override
    public int chestSlots() {
        return open.get(level, () -> {
            int max = Math.min(SLOTS, com.voidreclaimer.Config.CORE_CHEST_MAX_SLOTS.get());
            return AnchorRules.chestSlots(goggles.blocks(this), Math.min(max, com.voidreclaimer.Config.CORE_CHEST_SLOTS.get()), max,
                    com.voidreclaimer.Config.CORE_CHEST_BLOCKS_PER_SLOT.get());
        });
    }

    /** One more than the last slot that holds anything, so a screen can reach what a shrunken chest still holds. */
    @Override
    public int chestFilled() {
        for (int slot = items.size() - 1; slot >= 0; slot--) {
            if (!items.get(slot).isEmpty()) {
                return slot + 1;
            }
        }
        return 0;
    }

    /** A closed slot takes nothing, from a hopper or a hand; it still gives up what it holds. */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot < chestSlots();
    }

    /** Its station's block count as its goggles show it (kept a while, 0 in the world), for a readout. */
    public int stationBlocks() {
        return goggles.blocks(this);
    }

    /** Non-empty slots, for the peripheral. */
    public int filledSlots() {
        int count = 0;
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                count++;
            }
        }
        return count;
    }

    public static void serverTick(net.minecraft.world.level.Level level, BlockPos pos, BlockState state, StationCoreBlockEntity core) {
        core.goggles.tick(core);
        // Each core on its own tick of the period, by its place, so many cores don't all look on one tick.
        if (level instanceof net.minecraft.server.level.ServerLevel server
                && Math.floorMod(level.getGameTime() + pos.hashCode(), StationChunks.CHECK_TICKS) == 0) {
            StationChunks.tickCore(server, pos, core.id());
        }
    }

    @Override
    public boolean addToGoggleTooltip(java.util.List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return com.voidreclaimer.machine.MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    /** The station's name, how big it is, and how much faster the Replicator works near it. */
    @Override
    public void addMachineLines(java.util.List<Component> lines) {
        goggles.lines(this, lines);
    }

    /** The client gets what the goggles show, never the chest. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return goggles.updateTag(this);
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            Stations.track(this);
        }
    }

    /**
     * A Core placed with the id of another Core, which only a creative pick-block copy does (the item carries the original's
     * block entity data), takes a new id (the owner's answer to {@code n1118g-core-copy}). A Core whose original is gone, or not
     * loaded, keeps its id: it is the same station put back.
     */
    void takeNewIdIfHeld() {
        if (Stations.held(id, this)) {
            id = UUID.randomUUID();
            setChanged();
        }
    }

    /** The chest's title is the station's name (the container's own custom name is not used). */
    @Override
    protected Component getDefaultName() {
        return Component.literal(stationName());
    }

    /** The station's name is the container's name, one value: the container's own, read from the item as the core was placed, is never used. */
    @Override
    public Component getName() {
        return getDefaultName();
    }

    /** The station's own name, or none while it takes the default: what its item carries when it is broken. */
    @Override
    @Nullable
    public Component getCustomName() {
        return stationName.isBlank() ? null : Component.literal(stationName);
    }

    /** Its two lists: the plain slots' stacks it can't read, and the further slots' (each with its slot, its stack under "item"). */
    @Override
    public java.util.List<com.voidreclaimer.registry.KeepsUnread.KeptList> keptLists() {
        return java.util.List.of(new com.voidreclaimer.registry.KeepsUnread.KeptList(SavedStacks.ITEMS, entry -> entry, () -> keptPlain, list -> keptPlain = list),
                new com.voidreclaimer.registry.KeepsUnread.KeptList(MORE_ITEMS, entry -> entry.getCompound("item"), () -> keptMore, list -> keptMore = list));
    }

    /** A Station Core item renamed in an anvil names the station it becomes. */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        // The item's container component knows the plain slots only and empties every slot past its own: the slots it cannot
        // hold were loaded from the item's block entity data just before (a creative pick-block copy), and are put back.
        java.util.List<ItemStack> past = new java.util.ArrayList<>(items.subList(PLAIN_SLOTS, SLOTS));
        super.applyImplicitComponents(input);
        for (int slot = PLAIN_SLOTS; slot < SLOTS; slot++) {
            items.set(slot, past.get(slot - PLAIN_SLOTS));
        }
        Component custom = input.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
        if (custom != null) {
            stationName = custom.getString().strip();
        }
        // Set down from the item of a broken core, it keeps again what that core could not read (L134).
        SavedStacks.keepCarried(input.get(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get()), this);
    }

    /**
     * Breaking the core keeps the station's name on the item (its loot table copies {@code minecraft:custom_name}): the station's own
     * name, set by the item, CC or a rename, never the container's, so a name cleared since is not brought back.
     */
    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        // A container component holds 256 stacks at most and refuses more: it is given the plain slots only, as it always was.
        collecting = true;
        try {
            super.collectImplicitComponents(components);
        } finally {
            collecting = false;
        }
        components.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, getCustomName());
        // What it kept and can't read goes with its item, whole (L134); what can be read drops as its slots do.
        SavedStacks.carryUnread(components, this, components(), level == null ? null : level.registryAccess());
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return collecting ? plainSlots() : items;
    }

    /** Emptied (a command, or Sable once it has copied the block into a ship), it keeps nothing as saved either: else the break would drop a second copy. */
    @Override
    public void clearContent() {
        super.clearContent();
        keptPlain = java.util.List.of();
        keptMore = java.util.List.of();
    }

    /**
     * As the block breaks: drops what it kept as saved that can be read now, as its slots drop; the rest stays until the block's item takes
     * it ({@link #collectImplicitComponents}, L134), and is logged.
     */
    void dropKept(net.minecraft.world.level.Level level) {
        keptPlain = SavedStacks.dropKept(level, worldPosition, keptPlain, entry -> entry, "A Station Core");
        keptMore = SavedStacks.dropKept(level, worldPosition, keptMore, entry -> entry.getCompound("item"), "A Station Core");
    }

    /** A copy of the slots a plain container's save can hold. */
    private NonNullList<ItemStack> plainSlots() {
        NonNullList<ItemStack> plain = NonNullList.withSize(PLAIN_SLOTS, ItemStack.EMPTY);
        for (int slot = 0; slot < PLAIN_SLOTS; slot++) {
            plain.set(slot, items.get(slot));
        }
        return plain;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        // Never a shorter list than the chest: a slot past its end would throw.
        NonNullList<ItemStack> all = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        for (int slot = 0; slot < Math.min(SLOTS, items.size()); slot++) {
            all.set(slot, items.get(slot));
        }
        this.items = all;
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new StationCoreMenu(id, inventory, this);
    }

    /** Where it is and whether it is opened from afar, for the client's menu: written here, so every way of opening it sends it. */
    @Override
    public void writeClientSideData(AbstractContainerMenu menu, net.minecraft.network.RegistryFriendlyByteBuf buffer) {
        buffer.writeBlockPos(worldPosition);
        com.voidreclaimer.link.FarMenus.write(menu, buffer);
    }

    @Override
    public int getContainerSize() {
        return SLOTS;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        // Read strictly: a stack that can't be read whole is kept as saved and written back, never dropped (extensibility rule 9).
        keptPlain = SavedStacks.loadItems(tag, items.subList(0, PLAIN_SLOTS), registries, "A Station Core");
        keptMore = SavedStacks.fill(SavedStacks.entries(tag.getList(MORE_ITEMS, net.minecraft.nbt.Tag.TAG_COMPOUND)),
                items.subList(PLAIN_SLOTS, SLOTS), entry -> entry.getInt("slot") - PLAIN_SLOTS, entry -> entry.getCompound("item"), registries,
                "A Station Core");
        // Saved under "id" before, which a chunk's save overwrites with the block entity's type: read it only where it survived.
        if (tag.hasUUID("station_id")) {
            id = tag.getUUID("station_id");
        } else if (tag.hasUUID("id")) {
            id = tag.getUUID("id");
        }
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        shares.load(tag);
        stationName = tag.getString("station_name");
        goggles.load(tag);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        SavedStacks.saveItems(tag, plainSlots(), keptPlain, registries);
        net.minecraft.nbt.ListTag more = new net.minecraft.nbt.ListTag();
        for (int slot = PLAIN_SLOTS; slot < SLOTS; slot++) {
            ItemStack stack = items.get(slot);
            if (!stack.isEmpty()) {
                CompoundTag entry = new CompoundTag();
                entry.putInt("slot", slot);
                entry.put("item", stack.save(registries));
                more.add(entry);
            }
        }
        keptMore.forEach(entry -> more.add(entry.copy()));
        if (!more.isEmpty()) {
            tag.put(MORE_ITEMS, more);
        }
        tag.putUUID("station_id", id);
        if (owner != null) {
            tag.putUUID("owner", owner);
        }
        shares.save(tag);
        tag.putString("station_name", stationName);
        // The container's own name is never used (getName): saving it too would keep a second, stale name.
        tag.remove("CustomName");
    }

    /** Its name goes on the item as {@code minecraft:custom_name}, never twice. */
    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("station_name");
    }
}
