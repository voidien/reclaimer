package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.registry.ModBlockEntities;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * The Vessel Sensor's energy (the owner's answer of 2026-11-14, "the Vessel Sensor needs power"): a Forge Energy buffer of
 * {@link Config#VESSEL_SENSOR_FE_BUFFER}, filled through the standard capability from any energy mod, and each scan takes
 * {@link Config#VESSEL_SENSOR_FE_PER_SCAN} from it, each rangefinder ray {@link Config#VESSEL_SENSOR_FE_PER_RAY}, all or nothing. Nothing scans by itself but
 * for a wearer of a HUD Link Mk II aboard its vessel ({@link SensorContacts}): its ticker only tells the client, once a second at most, what the goggles and Jade show. The buffer is saved.
 */
public class VesselSensorBlockEntity extends BlockEntity implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, MachineGoggles.Readout {
    private static final String ENERGY = "energy";
    /** Ticks between checks of what the client's goggles show. */
    private static final int REFRESH_TICKS = 20;

    /** Every sensor loaded on the server, so the ones aboard a vessel are found without walking its blocks. */
    private static final Set<VesselSensorBlockEntity> LOADED = Collections.newSetFromMap(new WeakHashMap<>());

    private final IEnergyStorage energy = new Energy();
    private int stored;
    /** What the client was last sent for the goggles, so an unchanged sensor sends nothing. */
    private int sent = -1;

    public VesselSensorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.VESSEL_SENSOR.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) {
            LOADED.add(this);
        }
    }

    /** Back in the list if this sensor is put back without loading again: {@link #loaded} drops it once removed. */
    @Override
    public void clearRemoved() {
        super.clearRemoved();
        if (level instanceof ServerLevel) {
            LOADED.add(this);
        }
    }

    /** The sensors loaded in {@code level}, dropping any removed since. */
    public static List<VesselSensorBlockEntity> loaded(ServerLevel level) {
        LOADED.removeIf(BlockEntity::isRemoved);
        return LOADED.stream().filter(sensor -> sensor.level == level).toList();
    }

    /** Forge Energy input; nothing can be taken out. */
    public IEnergyStorage energy() {
        return energy;
    }

    public int storedEnergy() {
        return stored;
    }

    public int energyCapacity() {
        return Config.VESSEL_SENSOR_FE_BUFFER.get();
    }

    /** Forge Energy one scan takes. */
    public int scanCost() {
        return Config.VESSEL_SENSOR_FE_PER_SCAN.get();
    }

    /** Forge Energy one rangefinder ray takes. */
    public int rayCost() {
        return Config.VESSEL_SENSOR_FE_PER_RAY.get();
    }

    /** Takes one scan's energy and says true, or takes nothing and says false when the buffer holds less. */
    public boolean spendScan() {
        return spend(scanCost());
    }

    /** Takes one rangefinder ray's energy and says true, or takes nothing and says false when the buffer holds less. */
    public boolean spendRay() {
        return spend(rayCost());
    }

    private boolean spend(int cost) {
        int left = SensorEnergy.afterUse(stored, cost);
        if (left < 0) {
            return false;
        }
        if (left != stored) {
            stored = left;
            setChanged();
        }
        return true;
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, VesselSensorBlockEntity sensor) {
        if (level.getGameTime() % REFRESH_TICKS == 0 && sensor.stored != sensor.sent) {
            sensor.sent = sensor.stored;
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    /** What it holds and what a scan takes, or in gold that it holds too little for one: a computer's scan is refused then. */
    @Override
    public void addMachineLines(List<Component> lines) {
        MachineGoggles.energy(lines, stored, energyCapacity());
        boolean enough = SensorEnergy.afterUse(stored, scanCost()) >= 0;
        MachineGoggles.say(lines, enough ? ChatFormatting.GRAY : ChatFormatting.GOLD, enough ? "vessel_sensor.scan" : "vessel_sensor.low", scanCost());
    }

    /** The client gets what the goggles show: what it holds. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(ENERGY, stored);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stored = Math.max(0, tag.getInt(ENERGY));
    }

    private final class Energy implements IEnergyStorage {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int accepted = SensorEnergy.accepted(stored, energyCapacity(), maxReceive);
            if (!simulate && accepted > 0) {
                stored += accepted;
                setChanged();
            }
            return accepted;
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
