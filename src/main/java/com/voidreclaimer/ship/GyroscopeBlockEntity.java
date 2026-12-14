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
 * Helm or a computer ({@code setTurn}) asks. It is the one way to turn a ship that off-centre thrust doesn't give. It changes the ship's spin by a set rate, which it pays for
 * in torque out of the ship's own inertia, and it keeps enough energy back to stop what it started. The server tick decides the turn; the
 * physics tick only reads it, as a thruster's does.
 */
public class GyroscopeBlockEntity extends BlockEntity implements BlockEntitySubLevelActor,
        com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, com.voidreclaimer.machine.MachineGoggles.Readout {
    private static final Vector3dc STILL = new Vector3d();
    /** Less than this of its power isn't worth a Forge Energy a tick, which is all a tiny throttle would round up to on a ship at rest. */
    private static final double DEAD_BAND = 0.01;

    private final IEnergyStorage energy = new Energy();
    private int stored;
    /** How fast it is changing the ship's spin now, radians per second squared, in the ship's frame. */
    private volatile Vector3dc turning = STILL;
    private long commandedAt = Long.MIN_VALUE;
    /**
     * A computer's turn ({@code setTurn}): pitch, yaw and roll as the Helm's axes, each -1 to 1, which it carries out in its own tick while
     * that computer holds it, and a Helm leaves it out (the owner's answers {@code n1214e-q-thr-which}); not saved.
     */
    private final ComputerHold<Vector3dc> computer = new ComputerHold<>();
    /** On a client, how fast it turns the ship as the server said, degrees per second squared: a Helm's order is the server's alone. */
    private double turnSeen;
    /** What the goggles said when the client last heard, see {@link com.voidreclaimer.machine.MachineGoggles#shown}. */
    private int shown;

    public GyroscopeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GYROSCOPE.get(), pos, state);
    }

    public IEnergyStorage energy() {
        return energy;
    }

    public int storedEnergy() {
        return stored;
    }

    /** How it is changing the ship's spin now, radians per second squared about each of the ship's axes. */
    public Vector3dc turning() {
        return turning;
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
     * A Helm's order for this tick, carried out here and not in this block's own tick, so it acts on this tick's order whichever of the two
     * ticks first. It holds for this tick and the next.
     *
     * @param wanted   the turn it wants in the ship's frame, each axis -1 to 1
     * @param rate     what this Gyroscope gives at full power, radians per second squared
     * @param shipSpin the ship's spin in the ship's frame, radians per second
     * @param allStored the Forge Energy in all the ship's Gyroscopes
     */
    public void command(Vector3dc wanted, double rate, Vector3dc shipSpin, int allStored) {
        commandedAt = level == null ? 0 : level.getGameTime();
        Vector3d affordable = affordable(wanted, rate, shipSpin, allStored);
        double throttle = Math.min(1.0, affordable.length());
        if (throttle < DEAD_BAND || !Config.isEnabled("gyroscopeTurn")) {
            turning = STILL;
            return;
        }
        ThrusterMath.IonDraw draw = ThrusterMath.ionDraw(rate, Config.GYRO_FE_PER_TICK.get(), throttle, stored, 1.0);
        turning = draw.force() > 0.0 ? affordable.normalize(draw.force()) : STILL;
        if (draw.energy() > 0) {
            stored -= draw.energy();
            setChanged();
        }
    }

    /**
     * {@code wanted}, or only the part of it that brakes if the energy on the ship is down to what stopping takes. All of it, and at one
     * wheel's rate: stopping costs the same however many wheels share it. Everything else would spend what the brake needs, a turn across
     * the spin as much as one along it.
     */
    private static Vector3d affordable(Vector3dc wanted, double rate, Vector3dc spin, int allStored) {
        if (GyroscopeMath.maySpinUp(spin.length(), rate, allStored, Config.GYRO_FE_PER_TICK.get())) {
            return new Vector3d(wanted);
        }
        double along = wanted.dot(spin);
        return along < 0.0 ? new Vector3d(spin).mul(along / spin.lengthSquared()) : new Vector3d();
    }

    /**
     * {@code by} orders a turn, held until it lets go ({@link #releaseComputer}) or goes ({@link ComputerHold}): {@code pitch} nose up,
     * {@code yaw} turn left and {@code roll} roll right, each -1 to 1, as a Helm's axes are, in the frame of a Helm facing the ship's own
     * north (the gyroscope has no facing). The Helm steers with the other gyroscopes.
     */
    public void setComputerTurn(HelmBlockEntity.Computer by, double pitch, double yaw, double roll) {
        computer.set(by, GyroscopeMath.shipTurn(pitch, yaw, roll));
    }

    /** {@code by} lets go of the turn, if it holds it; whether it did. */
    public boolean releaseComputer(HelmBlockEntity.Computer by) {
        return computer.release(by);
    }

    /** Whether a computer holds it ({@code setTurn}): a Helm then leaves it out. */
    public boolean computerHeld() {
        return computer.isHeld();
    }

    /**
     * Stops when no Helm is asking any more: a Helm's order is carried out in {@link #command}. A computer's is carried out here, through the
     * same {@link #command}, so its energy, the {@code gyroscopeTurn} switch, the rate and the reserve to stop are a Helm's; only this
     * wheel's own energy counts toward that reserve.
     */
    public static void serverTick(Level level, BlockPos pos, BlockState state, GyroscopeBlockEntity gyro) {
        Vector3dc held = gyro.computer.held();
        if (held != null && level instanceof net.minecraft.server.level.ServerLevel server) {
            ServerSubLevel ship = Ships.shipAt(server, pos);
            if (ship != null && ship.getMassTracker() != null) {
                double mass = ship.getMassTracker().getMass();
                gyro.command(held, gyro.maxTurn(mass), HelmBlockEntity.motionInShipFrame(ship)[1], gyro.stored);
            }
        }
        if (level.getGameTime() - gyro.commandedAt > 1) {
            gyro.turning = STILL;
        }
        if (level.getGameTime() % 20 == 0 && level instanceof net.minecraft.server.level.ServerLevel server && !Ships.lingering(server, pos)) {
            int now = com.voidreclaimer.machine.MachineGoggles.shown(gyro::addMachineLines);
            if (now != gyro.shown) {
                gyro.shown = now;
                level.sendBlockUpdated(pos, state, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    public boolean addToGoggleTooltip(java.util.List<net.minecraft.network.chat.Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return com.voidreclaimer.machine.MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    /** Turning the ship and how fast, or why not, then its power. */
    @Override
    public void addMachineLines(java.util.List<net.minecraft.network.chat.Component> lines) {
        double turn = level != null && level.isClientSide ? turnSeen : turnNow();
        if (!Config.isEnabled("gyroscopeTurn")) {
            com.voidreclaimer.machine.MachineGoggles.say(lines, net.minecraft.ChatFormatting.GRAY, "thruster.off");
        } else if (turn > 0.0) {
            com.voidreclaimer.machine.MachineGoggles.say(lines, net.minecraft.ChatFormatting.AQUA, "gyroscope.turning", Math.round(turn));
        } else if (stored <= 0) {
            com.voidreclaimer.machine.MachineGoggles.say(lines, net.minecraft.ChatFormatting.GOLD, "thruster.no_power");
        } else {
            com.voidreclaimer.machine.MachineGoggles.say(lines, net.minecraft.ChatFormatting.GRAY, "gyroscope.idle");
        }
        com.voidreclaimer.machine.MachineGoggles.energy(lines, stored, Config.GYRO_FE_BUFFER.get());
    }

    /** The client gets what the goggles show: its power, and the turn only the server knows. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        tag.putDouble("turn", turnNow());
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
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
        if (tag.contains("turn")) {
            turnSeen = tag.getDouble("turn");
        }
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
