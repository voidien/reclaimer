package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * The Vessel Sensor's energy (the owner's answer of 2026-11-14, "the Vessel Sensor needs power"): a Forge Energy buffer of
 * {@link Config#VESSEL_SENSOR_FE_BUFFER}, filled through the standard capability from any energy mod, and each scan takes
 * {@link Config#VESSEL_SENSOR_FE_PER_SCAN} from it, each rangefinder ray {@link Config#VESSEL_SENSOR_FE_PER_RAY}, all or nothing. Nothing runs between scans, so it has no ticker. The buffer is saved.
 */
public class VesselSensorBlockEntity extends BlockEntity {
    private static final String ENERGY = "energy";

    private final IEnergyStorage energy = new Energy();
    private int stored;

    public VesselSensorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.VESSEL_SENSOR.get(), pos, state);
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
