package com.voidreclaimer.ship;

import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlockEntities;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * A Reaction Wheel Gyroscope: it turns the ship it is built into with no thrust and no thought for where it sits, for Forge Energy, when a
 * Helm asks. It is the one way to turn a ship that off-centre thrust doesn't give. The server tick decides the torque; the physics tick only
 * reads it, as a thruster's does.
 */
public class GyroscopeBlockEntity extends BlockEntity implements BlockEntitySubLevelActor {
    private static final Vector3dc STILL = new Vector3d();

    private final IEnergyStorage energy = new Energy();
    private int stored;
    /** What it is turning the ship with now, in the ship's frame. */
    private volatile Vector3dc torque = STILL;
    private final Vector3d commanded = new Vector3d();
    private long commandedAt = Long.MIN_VALUE;

    public GyroscopeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GYROSCOPE.get(), pos, state);
    }

    public IEnergyStorage energy() {
        return energy;
    }

    public int storedEnergy() {
        return stored;
    }

    /** How hard it is turning the ship now. */
    public double torque() {
        return torque.length();
    }

    /** The most it can turn the ship with, with the energy it has. */
    public double maxTorque() {
        return stored > 0 && Config.isEnabled("gyroscopeTurn") ? Config.GYRO_TORQUE.get() : 0.0;
    }

    /** A Helm's order for this tick: the turn it wants in the ship's frame, each axis -1 to 1. It holds for this tick and the next, whatever the tick order. */
    public void setCommandedTorque(Vector3dc wanted) {
        commanded.set(wanted);
        commandedAt = level == null ? 0 : level.getGameTime();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, GyroscopeBlockEntity gyro) {
        double throttle = level.getGameTime() - gyro.commandedAt <= 1 ? Math.min(1.0, gyro.commanded.length()) : 0.0;
        if (throttle <= 0.0 || !Config.isEnabled("gyroscopeTurn")) {
            gyro.torque = STILL;
            return;
        }
        ThrusterMath.IonDraw draw = ThrusterMath.ionDraw(Config.GYRO_TORQUE.get(), Config.GYRO_FE_PER_TICK.get(), throttle, gyro.stored);
        gyro.torque = draw.force() > 0.0 ? new Vector3d(gyro.commanded).normalize(draw.force()) : STILL;
        if (draw.energy() > 0) {
            gyro.stored -= draw.energy();
            gyro.setChanged();
        }
    }

    @Override
    public void sable$physicsTick(ServerSubLevel subLevel, RigidBodyHandle handle, double dt) {
        Vector3dc now = torque;
        if (now != STILL) {
            // Sable takes this in the ship's own frame, unlike the velocities it reports, which are the world's.
            handle.applyTorqueImpulse(new Vector3d(now).mul(dt));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("energy", stored);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stored = Math.max(0, tag.getInt("energy"));
    }

    /** Takes energy up to the configured buffer; gives none back. */
    private final class Energy implements IEnergyStorage {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int accepted = Math.max(0, Math.min(maxReceive, Config.GYRO_FE_BUFFER.get() - stored));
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
            return Config.GYRO_FE_BUFFER.get();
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
