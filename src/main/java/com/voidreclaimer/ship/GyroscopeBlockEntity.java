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
import org.joml.Matrix3d;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * A Reaction Wheel Gyroscope: it turns the ship it is built into with no thrust and no thought for where it sits, for Forge Energy, when a
 * Helm asks. It is the one way to turn a ship that off-centre thrust doesn't give. It changes the ship's spin by a set rate, which it pays for
 * in torque out of the ship's own inertia, and it keeps enough energy back to stop what it started. The server tick decides the turn; the
 * physics tick only reads it, as a thruster's does.
 */
public class GyroscopeBlockEntity extends BlockEntity implements BlockEntitySubLevelActor {
    private static final Vector3dc STILL = new Vector3d();

    private final IEnergyStorage energy = new Energy();
    private int stored;
    /** How fast it is changing the ship's spin now, radians per second squared, in the ship's frame. */
    private volatile Vector3dc turning = STILL;
    private final Vector3d commanded = new Vector3d();
    private final Vector3d spin = new Vector3d();
    private double commandedRate;
    private double allTurn;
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

    /** How fast it is changing the ship's spin now, degrees per second squared. */
    public double turnNow() {
        return Math.toDegrees(turning.length());
    }

    /** The most it can change the spin of a ship of {@code mass}, in radians per second squared, with the energy it has. */
    public double maxTurn(double mass) {
        return stored > 0 && Config.isEnabled("gyroscopeTurn")
                ? GyroscopeMath.turn(mass, Math.toRadians(Config.GYRO_TURN.get()), Config.GYRO_TURN_MASS.get()) : 0.0;
    }

    /**
     * A Helm's order for this tick. It holds for this tick and the next, whatever the tick order.
     *
     * @param wanted  the turn it wants in the ship's frame, each axis -1 to 1
     * @param rate    what this Gyroscope gives at full power, radians per second squared
     * @param shipSpin the ship's spin in the ship's frame, radians per second
     * @param all     what all the ship's Gyroscopes give, radians per second squared
     */
    public void command(Vector3dc wanted, double rate, Vector3dc shipSpin, double all) {
        commanded.set(wanted);
        spin.set(shipSpin);
        commandedRate = rate;
        allTurn = all;
        commandedAt = level == null ? 0 : level.getGameTime();
    }

    /** {@code commanded}, without any part that adds to the spin if the energy left couldn't stop it afterwards. */
    private Vector3d affordable() {
        Vector3d wanted = new Vector3d(commanded);
        double along = wanted.dot(spin);
        if (along > 0.0 && !GyroscopeMath.maySpinUp(spin.length(), allTurn, stored, Config.GYRO_FE_PER_TICK.get())) {
            wanted.fma(-along / spin.lengthSquared(), spin);
        }
        return wanted;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, GyroscopeBlockEntity gyro) {
        Vector3d wanted = level.getGameTime() - gyro.commandedAt <= 1 ? gyro.affordable() : new Vector3d();
        double throttle = Math.min(1.0, wanted.length());
        if (throttle <= 1.0E-6 || !Config.isEnabled("gyroscopeTurn")) {
            gyro.turning = STILL;
            return;
        }
        ThrusterMath.IonDraw draw = ThrusterMath.ionDraw(gyro.commandedRate, Config.GYRO_FE_PER_TICK.get(), throttle, gyro.stored);
        gyro.turning = draw.force() > 0.0 ? wanted.normalize(draw.force()) : STILL;
        if (draw.energy() > 0) {
            gyro.stored -= draw.energy();
            gyro.setChanged();
        }
    }

    @Override
    public void sable$physicsTick(ServerSubLevel subLevel, RigidBodyHandle handle, double dt) {
        Vector3dc now = turning;
        if (now != STILL && subLevel.getMassTracker() != null) {
            // The torque that makes this turn on this ship. Sable takes it in the ship's own frame, unlike the velocities it reports, which are the world's.
            Vector3d torque = new Matrix3d(subLevel.getMassTracker().getInverseInertiaTensor()).invert().transform(new Vector3d(now));
            if (torque.isFinite()) {
                handle.applyTorqueImpulse(torque.mul(dt));
            }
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
