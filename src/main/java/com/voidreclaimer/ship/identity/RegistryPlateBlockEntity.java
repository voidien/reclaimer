package com.voidreclaimer.ship.identity;

import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One Registry Plate's own data: its vessel's number in the register, as a Helm carries it, so a vessel with a plate and no Helm has an entry
 * too, and the words it shows, sent to clients when they change. On a station it shows the station's name and no number; docked, or set down as
 * blocks, it goes on showing its own vessel's.
 */
public class RegistryPlateBlockEntity extends BlockEntity implements VesselBlock {
    private static final String NUMBER_TAG = "vessel_number";
    private static final String NAME_TAG = "shown_name";
    private static final String SHOWN_NUMBER_TAG = "shown_number";
    /** Ticks between two looks at its vessel. */
    private static final int LOOK_TICKS = 20;

    private int vesselNumber;
    private String name = "";
    /** The number it shows, 0 for none: a station's plate keeps its old vessel's number and shows none. */
    private int shownNumber;
    /** The clamp that holds its vessel, as last looked for; null when none does. */
    @Nullable
    private DockingClampBlockEntity clamp;
    private boolean looked;

    public RegistryPlateBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.REGISTRY_PLATE.get(), pos, state);
    }

    /** The name it shows, "" for none. */
    public String shownName() {
        return name;
    }

    /** The number it shows, 0 for none. */
    public int shownNumber() {
        return shownNumber;
    }

    @Override
    public int carriedNumber() {
        return vesselNumber;
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, RegistryPlateBlockEntity plate) {
        if (level instanceof ServerLevel server && (!plate.looked || (server.getGameTime() + pos.asLong()) % LOOK_TICKS == 0)) {
            plate.looked = true;
            plate.look(server);
        }
    }

    private void look(ServerLevel server) {
        if (DockingClampBlockEntity.isLeaving(server, worldPosition)) {
            return;
        }
        ServerSubLevel ship = Ships.shipAt(server, worldPosition);
        boolean station = ship != null && StationAssembly.isStation(ship);
        // A clamp on another vessel holds a ship as a station's does: its blocks are then the host's, and its number stays its own.
        clamp = ship == null ? null : DockingClampBlockEntity.holding(server, worldPosition);
        if (ship != null && !station && clamp == null) {
            VesselRegister.Entry entry = ShipRegistry.claim(server, ship, vesselNumber);
            int number = entry == null ? 0 : entry.number();
            if (number != vesselNumber) {
                vesselNumber = number;
                setChanged();
            }
        }
        VesselRegister.Entry entry = vesselEntry();
        String unlisted = clamp != null ? VesselRegister.clean(clamp.dockedName()) : station && ship.getName() != null ? ship.getName() : "";
        show(entry != null ? entry.name() : unlisted, entry == null ? 0 : entry.number());
        // Sable moves a ship's blocks away without telling those left beside them.
        BlockState joined = RegistryPlateBlock.joined(getBlockState(), server, worldPosition);
        if (joined != getBlockState()) {
            server.setBlock(worldPosition, joined, Block.UPDATE_CLIENTS);
        }
    }

    private void show(String name, int number) {
        if (name.equals(this.name) && number == shownNumber) {
            return;
        }
        this.name = name;
        shownNumber = number;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Nullable
    @Override
    public VesselRegister.Entry vesselEntry() {
        if (vesselNumber <= 0 || !(level instanceof ServerLevel server)) {
            return null;
        }
        ServerSubLevel on = clamp != null ? null : Ships.shipAt(server, worldPosition);
        return on != null && StationAssembly.isStation(on) ? null : ShipRegistry.of(server.getServer()).of(vesselNumber);
    }

    @Override
    public boolean renameVessel(String to) {
        VesselRegister.Entry entry = vesselEntry();
        if (entry == null || !(level instanceof ServerLevel server)) {
            return false;
        }
        ShipRegistry.rename(server.getServer(), entry, to);
        DockingClampBlockEntity holder = DockingClampBlockEntity.holding(server, worldPosition);
        if (holder != null) {
            holder.renameDocked(entry.name());
        }
        show(entry.name(), entry.number());
        return true;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (vesselNumber > 0) {
            tag.putInt(NUMBER_TAG, vesselNumber);
        }
        tag.putString(NAME_TAG, name);
        tag.putInt(SHOWN_NUMBER_TAG, shownNumber);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        vesselNumber = Math.max(0, tag.getInt(NUMBER_TAG));
        name = VesselRegister.clean(tag.getString(NAME_TAG));
        shownNumber = Math.max(0, tag.getInt(SHOWN_NUMBER_TAG));
    }
}
