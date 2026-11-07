package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlockEntities;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Station Anchor: the small starter station core of First Structure. Sneak-use assembles the blocks connected to it
 * (up to {@code station.anchorMaxBlocks}) into a station, which is listed and marked on the HUD like any other, with a
 * Replicator speed of {@code station.anchorReplicatorSpeed} nearby, and a share of a Station Core's other perks: half its
 * Helper Drone charging and a quarter of its Uplink Seat perks (the owner's answer of 2026-11-06). It has no chest; holding its station still on its
 * charge comes next (the owner's answers of 2026-11-05).
 */
public class StationAnchorBlockEntity extends BlockEntity implements StationHeart,
        com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, com.voidreclaimer.machine.MachineGoggles.Readout {
    public static final String DEFAULT_NAME_KEY = "container.void_reclaimer.station_anchor";
    /** With {@code .before} or {@code .after}: an unnamed station's name round its word. */
    public static final String WORD_NAME_KEY = "station.void_reclaimer.name.anchor";

    private UUID id = UUID.randomUUID();
    @Nullable
    private UUID owner;
    /** The station's own name; empty means the default. Set from the item's custom name when placed, or by CC. */
    private String stationName = "";
    private final StationGoggles goggles = new StationGoggles();

    public StationAnchorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STATION_ANCHOR.get(), pos, state);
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
        return Config.ANCHOR_MAX_BLOCKS.get();
    }

    @Override
    public double replicatorSpeed() {
        return Config.ANCHOR_REPLICATOR_SPEED.get();
    }

    @Override
    public double droneChargeShare() {
        return Config.ANCHOR_DRONE_CHARGE_SHARE.get();
    }

    @Override
    public double seatShare() {
        return Config.ANCHOR_SEAT_SHARE.get();
    }

    public static void serverTick(net.minecraft.world.level.Level level, BlockPos pos, BlockState state, StationAnchorBlockEntity anchor) {
        anchor.goggles.tick(anchor);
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

    /** The client gets what the goggles show. */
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

    /** A Station Anchor item renamed in an anvil names the station it becomes. */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        Component custom = input.get(DataComponents.CUSTOM_NAME);
        if (custom != null) {
            stationName = custom.getString().strip();
        }
    }

    /** Breaking the anchor keeps the station's name on the item. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!stationName.isBlank()) {
            components.set(DataComponents.CUSTOM_NAME, Component.literal(stationName));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.hasUUID("station_id")) {
            id = tag.getUUID("station_id");
        }
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        stationName = tag.getString("station_name");
        goggles.load(tag);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putUUID("station_id", id);
        if (owner != null) {
            tag.putUUID("owner", owner);
        }
        tag.putString("station_name", stationName);
    }
}
