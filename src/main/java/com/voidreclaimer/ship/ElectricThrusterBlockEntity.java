package com.voidreclaimer.ship;

import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import com.voidreclaimer.hull.LightPower;
import com.voidreclaimer.machine.MachineGoggles;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * A thruster that runs on Forge Energy: while redstone holds the throttle open and its buffer has energy, it pushes the
 * ship it is built into, through Sable's physics tick. The energy comes from any energy mod, through the standard
 * capability, or from a touching electric thruster with more. A short supply gives a proportional push. The server tick decides
 * the force; the physics tick only reads it. The subclasses set the numbers.
 */
public abstract class ElectricThrusterBlockEntity extends BlockEntity implements BlockEntitySubLevelActor, ThrusterLike, EngineLook.Shown,
        com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, MachineGoggles.Readout {
    private final IEnergyStorage energy = new Energy();
    private int stored;
    private volatile double force;
    /** A Helm's throttle, or -1 when redstone decides; it holds for the game tick it was set in and the next, whatever the tick order. */
    private double commanded = -1;
    private long commandedAt = Long.MIN_VALUE;
    /** A computer's throttle ({@code setPower}), which beats a Helm and redstone while that computer holds it; not saved. */
    private final ComputerHold<Double> computer = new ComputerHold<>();
    /** The game tick it last fired in, and the energy that took: a Helm's command later in that tick fires it again. */
    private long firedAt = Long.MIN_VALUE;
    private int lastEnergy;
    /** On a client, the throttle it fires at as the server said, in percent, or -1 when it isn't firing: a Helm's command is the server's alone. */
    private int firingSeen = -1;
    /** On a client, the share of its force the air lets it keep as the server said, in percent. */
    private int airSeen = 100;
    /** What the goggles said when the client last heard, see {@link MachineGoggles#shown}. */
    private int shown;
    private final EngineLook look = new EngineLook();

    protected ElectricThrusterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    protected abstract boolean enabled();

    /** Force at full throttle. */
    protected abstract double baseForce();

    /** Forge Energy per tick at full throttle. */
    protected abstract int fePerTick();

    protected abstract int feBuffer();

    /** The share of {@link #baseForce} the air around it lets it push with, 0 to 1, on the server: all of it unless a subclass says. */
    protected double airShare() {
        return 1.0;
    }

    /** The air's share in percent: the server's own, or on a client what the server said. */
    private int airPercent() {
        if (level != null && level.isClientSide) {
            return airSeen;
        }
        return (int) Math.round(airShare() * 100.0);
    }

    /** Forge Energy input; nothing can be taken out. */
    public IEnergyStorage energy() {
        return energy;
    }

    public int storedEnergy() {
        return stored;
    }

    /** The force it pushes with right now (0 when not firing). */
    public double force() {
        return force;
    }

    /** The throttle, 0 to 1: a computer's while one holds it, else a Helm's command this tick, else redstone. */
    public double throttle() {
        Double held = computer.held();
        if (held != null) {
            return held;
        }
        if (commanded >= 0 && level != null && level.getGameTime() - commandedAt <= 1) {
            return commanded;
        }
        return level == null ? 0.0 : ThrusterMath.throttle(level.getBestNeighborSignal(worldPosition));
    }

    /**
     * {@code by} sets the throttle, 0 to 1, and holds it from redstone and a Helm until it lets go ({@link #releaseComputer}) or goes
     * ({@link ComputerHold}). The same throttle redstone or a Helm gives, through the same firing: nothing a player could not do.
     */
    public void setComputerThrottle(HelmBlockEntity.Computer by, double throttle) {
        computer.set(by, Math.max(0.0, Math.min(1.0, throttle)));
    }

    /** {@code by} lets go of the throttle, if it holds it; whether it did. */
    public boolean releaseComputer(HelmBlockEntity.Computer by) {
        return computer.release(by);
    }

    @Override
    public boolean computerHeld() {
        return computer.isHeld();
    }

    @Override
    public void setCommandedThrottle(double throttle) {
        commanded = Math.max(0.0, Math.min(1.0, throttle));
        commandedAt = level == null ? 0 : level.getGameTime();
        // A thruster that ticked before its Helm this tick has fired on last tick's command. It fires again on this one, so every
        // thruster of a ship answers the Helm in the same tick whatever the tick order: a turn hold asking a tick late never settles.
        if (level != null && !level.isClientSide && firedAt == commandedAt) {
            stored += lastEnergy;
            fire();
        }
    }

    /** Force at full throttle with the energy it has and the air it is in: full with any charge (the next tick's draw will say). */
    @Override
    public double maxForce() {
        return stored > 0 ? baseForce() * airShare() : 0.0;
    }

    /** Charged or not: the question is whether it could lift there, and a battery fills. */
    @Override
    public double maxForceAt(net.minecraft.server.level.ServerLevel there, org.joml.Vector3dc at) {
        return baseForce() * airShareAt(there, at);
    }

    /** {@link #airShare} if it stood at {@code at} in {@code there}. */
    protected double airShareAt(net.minecraft.server.level.ServerLevel there, org.joml.Vector3dc at) {
        return 1.0;
    }

    @Override
    public Direction pushDirection() {
        return getBlockState().getValue(IonThrusterBlock.FACING).getOpposite();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ElectricThrusterBlockEntity thruster) {
        tellClients(level, pos, state, thruster);
        thruster.firedAt = level.getGameTime();
        thruster.fire();
        // Thrusters share at different ticks, by where they are, as ship lights do, so a ship's worth never works on the same tick.
        if (Math.floorMod(level.getGameTime() + pos.asLong(), LightPower.STEP) == 0) {
            thruster.share(level, pos);
        }
    }

    /**
     * Hands charge on to each touching electric thruster (Ion or RCS) with less, by the ship lights' rule ({@link LightPower#share}: half
     * the difference, so it only runs downhill), so one cable feeds a cluster of jets (i099). A gap breaks it.
     */
    private void share(Level level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            if (stored <= 1) {
                return;
            }
            BlockPos next = pos.relative(direction);
            if (level.isLoaded(next) && level.getBlockEntity(next) instanceof ElectricThrusterBlockEntity other) {
                int moved = LightPower.share(stored, other.stored, other.feBuffer() - other.stored);
                if (moved > 0) {
                    stored -= moved;
                    other.stored += moved;
                    setChanged();
                    other.setChanged();
                }
            }
        }
    }

    /** Sets the force for the throttle it has now, and pays for it. */
    private void fire() {
        lastEnergy = 0;
        double throttle = throttle();
        if (!enabled() || throttle <= 0.0) {
            force = 0.0;
            return;
        }
        // Air weakens the push and the draw alike: in air it pushes less and takes less for it.
        ThrusterMath.IonDraw draw = ThrusterMath.ionDraw(baseForce(), fePerTick(), throttle, stored, airShare());
        force = draw.force();
        if (draw.energy() > 0) {
            stored -= draw.energy();
            lastEnergy = draw.energy();
            setChanged();
        }
    }

    /** What a client knows of it is what the goggles show: it hears once a second, when that has changed, and when its plume does ({@link EngineLook#tell}). */
    private static void tellClients(Level level, BlockPos pos, BlockState state, ElectricThrusterBlockEntity thruster) {
        boolean plume = thruster.plumeChanged();
        if ((plume || level.getGameTime() % 20 == 0) && level instanceof net.minecraft.server.level.ServerLevel server && !Ships.lingering(server, pos)) {
            int now = MachineGoggles.shown(thruster::addMachineLines);
            if (plume || now != thruster.shown) {
                thruster.shown = now;
                level.sendBlockUpdated(pos, state, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    public EngineLook look() {
        return look;
    }

    /** Whether clients must hear now that its plume has changed: the force is the last tick's, in full. */
    private boolean plumeChanged() {
        return look.tell(EngineLook.step(force / Math.max(1.0E-6, baseForce())), level.getGameTime());
    }

    /** The throttle it fires at now, in percent, or -1 when it isn't firing. */
    private int firing() {
        if (level != null && level.isClientSide) {
            return firingSeen;
        }
        return force > 0.0 ? (int) Math.round(throttle() * 100.0) : -1;
    }

    @Override
    public boolean addToGoggleTooltip(java.util.List<net.minecraft.network.chat.Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    /** Firing and at what throttle, or why not, then its power. */
    @Override
    public void addMachineLines(java.util.List<net.minecraft.network.chat.Component> lines) {
        int firing = firing();
        if (!enabled()) {
            MachineGoggles.say(lines, net.minecraft.ChatFormatting.GRAY, "thruster.off");
        } else if (firing >= 0) {
            MachineGoggles.say(lines, net.minecraft.ChatFormatting.AQUA, "thruster.firing", firing);
        } else if (stored <= 0) {
            MachineGoggles.say(lines, net.minecraft.ChatFormatting.GOLD, "thruster.no_power");
        } else {
            MachineGoggles.say(lines, net.minecraft.ChatFormatting.GRAY, "thruster.idle");
        }
        int air = airPercent();
        if (enabled() && air < 100) {
            MachineGoggles.say(lines, net.minecraft.ChatFormatting.GOLD, "thruster.in_air", air);
        }
        MachineGoggles.energy(lines, stored, feBuffer());
    }

    /** The client gets what the goggles show: its power, and the throttle only the server knows. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        tag.putInt("firing", firing());
        tag.putInt("air", airPercent());
        tag.putInt("plume", look.told());
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void sable$physicsTick(ServerSubLevel subLevel, RigidBodyHandle handle, double dt) {
        double current = force;
        if (current > 0.0) {
            ThrusterPush.apply(subLevel, worldPosition, pushDirection(), current, dt);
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
        if (tag.contains("firing")) {
            firingSeen = tag.getInt("firing");
        }
        if (tag.contains("air")) {
            airSeen = tag.getInt("air");
        }
        if (tag.contains("plume")) {
            look.hear(tag.getInt("plume"));
        }
    }

    /** Takes energy up to the configured buffer; gives none back. */
    private final class Energy implements IEnergyStorage {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int accepted = Math.max(0, Math.min(maxReceive, feBuffer() - stored));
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
            return feBuffer();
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
