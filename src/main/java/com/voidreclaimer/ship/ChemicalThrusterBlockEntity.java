package com.voidreclaimer.ship;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.voidreclaimer.Config;
import com.voidreclaimer.api.ship.ThrusterFuel;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.machine.MachineMath;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModDataMaps;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * A Chemical Thruster: while redstone holds the throttle open, the shaft turns and the tank holds a fuel from the
 * {@code thruster_fuel} data map, it burns fuel and pushes the ship it is built into, through Sable's physics tick. The
 * force acts at the block, so one placed off-centre also turns the ship. The server tick decides the force; the physics
 * tick only reads it.
 */
public class ChemicalThrusterBlockEntity extends KineticBlockEntity implements BlockEntitySubLevelActor, ThrusterLike, EngineLook.Shown, MachineGoggles.Readout {
    private final FluidTank tank = new FluidTank(Config.THRUSTER_TANK.getDefault(), stack -> fuelOf(stack) != null);
    /** Fractions of a mB already burned but not yet taken from the tank. */
    private double burnDebt;
    /** A Helm's throttle, or -1 when redstone decides; it holds for the game tick it was set in and the next, whatever the tick order. */
    private double commanded = -1;
    private long commandedAt = Long.MIN_VALUE;
    /** A computer's throttle ({@code setPower}), which beats a Helm and redstone while that computer holds it; not saved. */
    private final ComputerHold<Double> computer = new ComputerHold<>();
    /** The game tick it last fired in, and the fuel that took in mB: a Helm's command later in that tick fires it again. */
    private long firedAt = Long.MIN_VALUE;
    private double lastBurn;
    private volatile double force;
    /** On a client, the throttle it fires at as the server said, in percent, or -1 when it isn't firing: a Helm's command is the server's alone. */
    private int firingSeen = -1;
    /** What the goggles said when the client last heard, see {@link MachineGoggles#shown}. */
    private int shown;
    private final EngineLook look = new EngineLook();

    public ChemicalThrusterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public ChemicalThrusterBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntities.CHEMICAL_THRUSTER.get(), pos, state);
    }

    /** What {@code stack} is worth to this engine: null if it won't burn it. */
    @Nullable
    protected ThrusterFuel fuelOf(FluidStack stack) {
        return stack.isEmpty() ? null : stack.getFluidHolder().getData(ModDataMaps.THRUSTER_FUEL);
    }

    /** Force at full throttle on a fuel worth 1. */
    protected double fullForce() {
        return Config.CHEMICAL_THRUST.get();
    }

    /** Whether it can fire here at all. */
    public boolean works() {
        return Config.isEnabled("chemicalThruster");
    }

    /** What pipes see: only fuels go in. */
    public IFluidHandler fluids() {
        return tank;
    }

    public FluidTank tank() {
        return tank;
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
            burnDebt -= lastBurn;
            fire();
        }
    }

    /** Force at full throttle with the fuel and spin it has. */
    @Override
    public double maxForce() {
        ThrusterFuel fuel = fuelOf(tank.getFluid());
        if (fuel == null || tank.isEmpty() || level == null || !works()) {
            return 0.0;
        }
        double spin = MachineMath.progressPerTick(getSpeed(), Config.MACHINE_MIN_RPM.get());
        return ThrusterMath.chemicalForce(fullForce(), fuel.thrust(), 1.0, spin);
    }

    /** With its shaft at full speed, whatever it turns at now: that is the pilot's to raise, and air weakens no Chemical Thruster. */
    @Override
    public double maxForceAt(net.minecraft.server.level.ServerLevel there, org.joml.Vector3dc at) {
        ThrusterFuel fuel = fuelOf(tank.getFluid());
        return fuel == null || tank.isEmpty() || level == null || !works() ? 0.0 : ThrusterMath.chemicalForce(fullForce(), fuel.thrust(), 1.0, 1.0);
    }

    /** The way the ship is pushed: away from the nozzle. */
    @Override
    public Direction pushDirection() {
        return getBlockState().getValue(ChemicalThrusterBlock.FACING).getOpposite();
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) {
            return;
        }
        if (tank.getCapacity() != Config.THRUSTER_TANK.get()) {
            tank.setCapacity(Config.THRUSTER_TANK.get());
        }
        if (plumeChanged() && level instanceof net.minecraft.server.level.ServerLevel server && !Ships.lingering(server, worldPosition)) {
            sendData();
        }
        firedAt = level.getGameTime();
        fire();
    }

    /** Sets the force for the throttle it has now, and burns the fuel for it. */
    private void fire() {
        lastBurn = 0.0;
        ThrusterFuel fuel = fuelOf(tank.getFluid());
        double throttle = throttle();
        double spin = MachineMath.progressPerTick(getSpeed(), Config.MACHINE_MIN_RPM.get());
        if (!works() || fuel == null || throttle <= 0.0 || spin <= 0.0) {
            force = 0.0;
            return;
        }
        lastBurn = ThrusterMath.burn(fuel.burn(), throttle, spin);
        burnDebt += lastBurn;
        int whole = (int) Math.floor(burnDebt);
        if (whole > 0) {
            burnDebt -= tank.drain(whole, IFluidHandler.FluidAction.EXECUTE).getAmount();
            setChanged();
        }
        force = tank.isEmpty() ? 0.0 : ThrusterMath.chemicalForce(fullForce(), fuel.thrust(), throttle, spin);
    }

    @Override
    public void sable$physicsTick(ServerSubLevel subLevel, RigidBodyHandle handle, double dt) {
        double current = force;
        if (current <= 0.0) {
            return;
        }
        ThrusterPush.apply(subLevel, worldPosition, pushDirection(), current, dt);
    }

    /** What a client knows of it is what the goggles show, so it hears when that changes, about twice a second at most. */
    @Override
    public void lazyTick() {
        super.lazyTick();
        // Not from a removed ship's lingering plot, where Sable refuses a block update.
        if (level instanceof net.minecraft.server.level.ServerLevel server && !Ships.lingering(server, worldPosition)) {
            int now = MachineGoggles.shown(this::addMachineLines);
            if (now != shown) {
                shown = now;
                sendData();
            }
        }
    }

    @Override
    public EngineLook look() {
        return look;
    }

    @Override
    public EnginePlume plume() {
        return EnginePlume.CHEMICAL;
    }

    /** Whether clients must hear now that its plume has changed: the force is the last tick's, in full. */
    private boolean plumeChanged() {
        return look.tell(EngineLook.step(force / Math.max(1.0E-6, fullForce())), level.getGameTime());
    }

    /** The throttle it fires at now, in percent, or -1 when it isn't firing. */
    private int firing() {
        if (level != null && level.isClientSide) {
            return firingSeen;
        }
        return force > 0.0 ? (int) Math.round(throttle() * 100.0) : -1;
    }

    @Override
    public boolean addToGoggleTooltip(java.util.List<net.minecraft.network.chat.Component> tooltip, boolean sneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, super.addToGoggleTooltip(tooltip, sneaking), getBlockState().getBlock().getName(), this);
    }

    /** Firing and at what throttle, or why not, then its fuel. */
    @Override
    public void addMachineLines(java.util.List<net.minecraft.network.chat.Component> lines) {
        int firing = firing();
        if (!works()) {
            MachineGoggles.say(lines, net.minecraft.ChatFormatting.GOLD, notHere());
        } else if (firing >= 0) {
            MachineGoggles.say(lines, net.minecraft.ChatFormatting.AQUA, "thruster.firing", firing);
        } else if (tank.isEmpty()) {
            MachineGoggles.say(lines, net.minecraft.ChatFormatting.GOLD, "thruster.no_fuel");
        } else if (MachineMath.progressPerTick(getSpeed(), Config.MACHINE_MIN_RPM.get()) <= 0.0) {
            MachineGoggles.say(lines, net.minecraft.ChatFormatting.GOLD, "thruster.slow");
        } else {
            MachineGoggles.say(lines, net.minecraft.ChatFormatting.GRAY, "thruster.idle");
        }
        if (!tank.isEmpty()) {
            MachineGoggles.tank(lines, tank.getFluid().getHoverName(), tank.getFluid(), tank.getCapacity());
        }
    }

    /** The goggles' word for why it won't fire where it is. */
    protected String notHere() {
        return "thruster.off";
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("tank", tank.writeToNBT(registries, new CompoundTag()));
        tag.putDouble("burn_debt", burnDebt);
        if (clientPacket) {
            tag.putInt("firing", firing());
            tag.putInt("plume", look.told());
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        tank.readFromNBT(registries, tag.getCompound("tank"));
        burnDebt = tag.getDouble("burn_debt");
        if (clientPacket) {
            firingSeen = tag.getInt("firing");
            look.hear(tag.getInt("plume"));
        }
    }
}
