package com.voidreclaimer.machine;

import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Solar Tracker: the first rotation source in space, turned by sunlight (the owner's answer, {@code docs/progression.md},
 * "Rotation and FE"). It turns at {@code solarTrackerRpm} whenever sky light reaches the block above it, and gives up to
 * {@code solarTrackerStress} SU, in proportion to the light ({@link SolarOutput}): deep space's sun is full output.
 */
public class SolarTrackerBlockEntity extends GeneratingKineticBlockEntity implements MachineGoggles.Readout {
    /** Ticks between looks at the light. */
    private static final int REFRESH_TICKS = 20;

    /** The effective sky light it last turned by, on the server read from the world and on a client as the server said. */
    private int light = -1;
    /** What the goggles said when the client last heard, see {@link MachineGoggles#shown}. */
    private int shown;

    public SolarTrackerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public SolarTrackerBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntities.SOLAR_TRACKER.get(), pos, state);
    }

    /**
     * A tracker just loaded reads its light before Create adds it to the network it was saved in. Create takes a loaded source's
     * saved capacity back out of what the network remembers at the speed the source says it gives at that moment
     * ({@code KineticNetwork.addSilently}); a tracker that did not know its light yet said 0, so the network kept the saved capacity
     * and got the tracker's own again a tick later: one more tracker's worth of stress at every load of the world (seen in a client on
     * 2026-11-23, 256 SU grown to 1,280). A tracker just placed starts here too, as it did on its first look at the light.
     */
    @Override
    public void initialize() {
        boolean first = light < 0 && level != null && !level.isClientSide;
        if (first) {
            light = Sunlight.at(level, worldPosition);
        }
        super.initialize();
        if (first) {
            updateGeneratedRotation();
            sendData();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide || (light >= 0 && level.getGameTime() % REFRESH_TICKS != 0)) {
            return;
        }
        refresh();
    }

    /** Reads the light again and tells the network when what it gives changes. The server's tick calls it once a second. */
    public void refresh() {
        if (level == null || level.isClientSide) {
            return;
        }
        int now = Sunlight.at(level, worldPosition);
        if (now != light) {
            light = now;
            updateGeneratedRotation();
            sendData();
        }
    }

    /** The effective sky light it turns by, 0 to 15 (deep space gives {@link SolarOutput#FULL_SKY_LIGHT}). */
    public int light() {
        return Math.max(0, light);
    }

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
        return MachineGoggles.goggles(tooltip, super.addToGoggleTooltip(tooltip, sneaking), getBlockState().getBlock().getName(), this);
    }

    /**
     * What the goggles and Jade add (the goggles under Create's capacity): how much sunlight reaches it and what that gives, its speed and
     * its stress, as the Solar Panel says its FE (first-hour pass, 2026-11-21: Jade alone said only the light, and a player without goggles
     * could not tell what a tracker makes).
     */
    @Override
    public void addMachineLines(java.util.List<Component> tooltip) {
        if (light() <= 0) {
            MachineGoggles.say(tooltip, ChatFormatting.GOLD, "solar_tracker.dark");
        } else {
            int speed = Math.round(Math.abs(getGeneratedSpeed()));
            MachineGoggles.say(tooltip, ChatFormatting.GRAY, "solar_tracker.sunlight", Math.round(SolarOutput.share(light()) * 100f), speed,
                    speed > 0 ? SolarOutput.stress(light(), fullStress()) : 0);
            // Read where the lines are made, on either side: both know the light, and the readout's own count tells the server to send.
            if (level != null && Sunlight.shaded(level, worldPosition)) {
                MachineGoggles.say(tooltip, ChatFormatting.GOLD, "solar_tracker.shaded");
            }
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putInt("sky_light", light());
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            light = tag.getInt("sky_light");
        }
    }

    /** The speed it turns at in any sunlight; a stronger tracker gives its own. */
    public int rpm() {
        return Config.SOLAR_TRACKER_RPM.get();
    }

    /** The stress it gives in full sun, in SU; a stronger tracker gives its own. */
    public double fullStress() {
        return Config.SOLAR_TRACKER_STRESS.get();
    }

    @Override
    public float getGeneratedSpeed() {
        return Config.isEnabled("solarTracker") ? SolarOutput.speed(light(), rpm()) : 0f;
    }

    /** Stress per RPM, so the network gets the light's share of {@link #fullStress()} SU. */
    @Override
    public float calculateAddedStressCapacity() {
        float perRpm = SolarOutput.capacityPerRpm(light(), fullStress(), rpm());
        this.lastCapacityProvided = perRpm;
        return perRpm;
    }
}
