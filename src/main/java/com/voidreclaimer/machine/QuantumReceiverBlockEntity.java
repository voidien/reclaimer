package com.voidreclaimer.machine;

import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.voidreclaimer.Config;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Sub-Light Quantum Receiver: a rotation source fed by the Dyson Sphere. Its output is proportional to the Shell Truss
 * Modules launched, from nothing up to the configured maximum (262,144 SU at 128 RPM) once the shell is complete. It works in
 * any dimension on the server, so a Receiver on a ship or on Ruined Earth draws on the same sphere.
 */
public class QuantumReceiverBlockEntity extends GeneratingKineticBlockEntity implements MachineGoggles.Readout {
    /** Ticks between looks at the sphere's progress. */
    private static final int REFRESH_TICKS = 20;

    /** Receivers loaded on the client, so the deep space sky can draw their power beams. Pruned by the sky when a block is gone. */
    public static final java.util.Set<BlockPos> CLIENT_RECEIVERS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private long seenTrusses = -1;
    private long seenTotal = -1;
    /** On a client, the sphere's trusses as the server said: a client has no sphere. */
    private long shownTrusses;
    private long shownTotal;
    /** What the goggles said when the client last heard, see {@link MachineGoggles#shown}. */
    private int shown;

    public QuantumReceiverBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public QuantumReceiverBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntities.QUANTUM_RECEIVER.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide) {
            CLIENT_RECEIVERS.add(worldPosition);
        }
    }

    @Override
    public void remove() {
        super.remove();
        if (level != null && level.isClientSide) {
            CLIENT_RECEIVERS.remove(worldPosition);
        }
    }

    private DysonSphereData sphere() {
        if (level instanceof ServerLevel server) {
            return DysonSphereData.of(server.getServer());
        }
        return DysonSphereData.createDefault();
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide || level.getGameTime() % REFRESH_TICKS != 0) {
            return;
        }
        DysonSphereData data = sphere();
        if (data.trusses() != seenTrusses || data.shellTotal() != seenTotal) {
            seenTrusses = data.trusses();
            seenTotal = data.shellTotal();
            updateGeneratedRotation();
        }
    }

    /** What a client knows of it is what the goggles show, so it hears when that changes. */
    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level != null && !level.isClientSide) {
            int now = MachineGoggles.shown(this::addMachineLines);
            if (now != shown) {
                shown = now;
                sendData();
            }
        }
    }

    @Override
    public boolean addToGoggleTooltip(java.util.List<Component> tooltip, boolean sneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, super.addToGoggleTooltip(tooltip, sneaking), getBlockState().getBlock().getName(), this);
    }

    /** What the goggles add under Create's capacity: how much of the Dyson shell is up, which sets what it gives. */
    @Override
    public void addMachineLines(java.util.List<Component> tooltip) {
        boolean client = level != null && level.isClientSide;
        long trusses = client ? shownTrusses : sphere().trusses();
        long total = client ? shownTotal : sphere().shellTotal();
        if (trusses <= 0) {
            MachineGoggles.say(tooltip, ChatFormatting.GOLD, "receiver.no_shell");
        } else {
            MachineGoggles.say(tooltip, ChatFormatting.GRAY, "receiver.shell", trusses, total);
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            DysonSphereData data = sphere();
            tag.putLong("trusses", data.trusses());
            tag.putLong("shell", data.shellTotal());
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            shownTrusses = tag.getLong("trusses");
            shownTotal = tag.getLong("shell");
        }
    }

    @Override
    public float getGeneratedSpeed() {
        long trusses = level != null && level.isClientSide ? shownTrusses : sphere().trusses();
        return Config.isEnabled("quantumReceiver") && trusses > 0 ? Config.RECEIVER_RPM.get() : 0f;
    }

    /** Stress per RPM, so that the whole network gets {@code receiverMaxStress} SU at the full shell. */
    @Override
    public float calculateAddedStressCapacity() {
        // A client has no sphere, so it works from what the server sent: the goggles' stress capacity then reads right.
        boolean client = level != null && level.isClientSide;
        DysonSphereData data = sphere();
        float perRpm = MassDriverMath.receiverCapacityPerRpm(client ? shownTrusses : data.trusses(), client ? shownTotal : data.shellTotal(),
                Config.RECEIVER_MAX_STRESS.get(), Config.RECEIVER_RPM.get());
        this.lastCapacityProvided = perRpm;
        return perRpm;
    }
}
