package com.voidreclaimer.station;

import com.voidreclaimer.registry.ModBlockEntities;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The heart of a station: a name (the item's custom name when placed, or set through CC), a shared chest of
 * {@value #SLOTS} slots, and the owner who placed it. Built into a Sable hull it makes that hull a station: assembled
 * and disassembled from here (see {@link StationAssembly}), listed and marked on the HUD ({@link Stations}), a faster
 * Replicator nearby, and a respawn point that moves with it when a Backup Core is aboard.
 */
public class StationCoreBlockEntity extends BaseContainerBlockEntity implements StationHeart,
        com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, com.voidreclaimer.machine.MachineGoggles.Readout {
    public static final int SLOTS = 27;
    public static final String DEFAULT_NAME_KEY = "container.void_reclaimer.station";
    /** With {@code .before} or {@code .after}: an unnamed station's name round its word. */
    public static final String WORD_NAME_KEY = "station.void_reclaimer.name.station";

    private NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private UUID id = UUID.randomUUID();
    @Nullable
    private UUID owner;
    /** The station's own name; empty means the default. Set from the item's custom name when placed, or by CC. */
    private String stationName = "";
    private final StationGoggles goggles = new StationGoggles();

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

    public void setOwner(@Nullable UUID owner) {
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

    @Override
    public int maxBlocks() {
        return com.voidreclaimer.Config.STATION_MAX_BLOCKS.get();
    }

    @Override
    public double replicatorSpeed() {
        return com.voidreclaimer.Config.STATION_REPLICATOR_SPEED.get();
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
    }

    @Override
    public boolean addToGoggleTooltip(java.util.List<Component> tooltip, boolean isPlayerSneaking) {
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

    /** The chest's title is the station's name (the container's own custom name is not used). */
    @Override
    protected Component getDefaultName() {
        return Component.literal(stationName());
    }

    /** A Station Core item renamed in an anvil names the station it becomes. */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        Component custom = input.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
        if (custom != null) {
            stationName = custom.getString().strip();
        }
    }

    /** Breaking the core keeps the station's name on the item. */
    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!stationName.isBlank()) {
            components.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal(stationName));
        }
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return ChestMenu.threeRows(id, inventory, this);
    }

    @Override
    public int getContainerSize() {
        return SLOTS;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        // Saved under "id" before, which a chunk's save overwrites with the block entity's type: read it only where it survived.
        if (tag.hasUUID("station_id")) {
            id = tag.getUUID("station_id");
        } else if (tag.hasUUID("id")) {
            id = tag.getUUID("id");
        }
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        stationName = tag.getString("station_name");
        goggles.load(tag);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putUUID("station_id", id);
        if (owner != null) {
            tag.putUUID("owner", owner);
        }
        tag.putString("station_name", stationName);
    }
}
