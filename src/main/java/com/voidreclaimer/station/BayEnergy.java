package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * A Repair Bay's Forge Energy (crash plan PR 8, bay-work), as the Fabricator keeps its own: a buffer filled from any side
 * ({@code repairBay.feBuffer}, nothing taken out), and what it lacks for a block drawn from the batteries touching the bay. Spent all or
 * nothing; a refund goes back to the buffer and what does not fit to the batteries, never lost.
 */
public final class BayEnergy implements IEnergyStorage {
    private final RepairBayBlockEntity bay;
    private int stored;

    BayEnergy(RepairBayBlockEntity bay) {
        this.bay = bay;
    }

    public int stored() {
        return stored;
    }

    /** Sets what the buffer holds, as loaded (never more than it holds at most). */
    void load(int fe) {
        stored = Math.max(0, Math.min(fe, getMaxEnergyStored()));
    }

    /** What the buffer holds and the batteries touching the bay would give now. */
    public long available() {
        return (long) stored + pull(Integer.MAX_VALUE, true);
    }

    /** Spends {@code fe}: the buffer first, then the batteries. All or nothing: false, and nothing taken, when they hold too little. */
    public boolean spend(int fe) {
        if (fe <= 0) {
            return true;
        }
        int fromBuffer = Math.min(stored, fe);
        int lacking = fe - fromBuffer;
        if (lacking > 0 && pull(lacking, true) < lacking) {
            return false;
        }
        if (lacking > 0) {
            int drawn = pull(lacking, false);
            if (drawn < lacking) {
                refund(drawn); // a battery gave less than it said: kept, not lost
                return false;
            }
        }
        stored -= fromBuffer;
        bay.setChanged();
        return true;
    }

    /** Puts back {@code fe} a block's work spent and did not use: into the buffer, the rest into the batteries touching the bay. */
    public void refund(int fe) {
        if (fe <= 0) {
            return;
        }
        int toBuffer = Math.max(0, Math.min(fe, getMaxEnergyStored() - stored));
        stored += toBuffer;
        int rest = fe - toBuffer;
        for (IEnergyStorage battery : batteries()) {
            if (rest <= 0) {
                break;
            }
            if (battery.canReceive()) {
                rest -= Math.max(0, battery.receiveEnergy(rest, false));
            }
        }
        bay.setChanged();
    }

    /** The energy storage touching the bay that lets energy be taken out, each once (a multiblock on several faces is one store). */
    private List<IEnergyStorage> batteries() {
        List<IEnergyStorage> found = new ArrayList<>();
        if (!(bay.getLevel() instanceof ServerLevel server)) {
            return found;
        }
        BlockPos pos = bay.getBlockPos();
        for (Direction side : Direction.values()) {
            BlockPos at = pos.relative(side);
            if (!server.isLoaded(at)) {
                continue;
            }
            IEnergyStorage battery = server.getCapability(Capabilities.EnergyStorage.BLOCK, at, side.getOpposite());
            if (battery != null && battery != this && battery.canExtract() && found.stream().noneMatch(other -> other == battery)) {
                found.add(battery);
            }
        }
        return found;
    }

    private int pull(int want, boolean simulate) {
        if (want <= 0) {
            return 0;
        }
        long got = 0;
        for (IEnergyStorage battery : batteries()) {
            if (got >= want) {
                break;
            }
            got += Math.max(0, battery.extractEnergy((int) Math.min(Integer.MAX_VALUE, want - got), simulate));
        }
        return (int) Math.min(Integer.MAX_VALUE, got);
    }

    @Override
    public int receiveEnergy(int maxReceive, boolean simulate) {
        int accepted = Math.max(0, Math.min(maxReceive, getMaxEnergyStored() - stored));
        if (!simulate && accepted > 0) {
            stored += accepted;
            bay.setChanged();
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
        return Config.REPAIR_BAY_FE_BUFFER.get();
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
