package com.voidreclaimer.helper;

import com.voidreclaimer.Config;
import com.voidreclaimer.energy.BodyCharge;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.ship.Ships;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * A Charging Pad. It runs on Forge Energy from any energy mod, through the standard capability, and pays per drone it charges, so an idle pad costs
 * nothing. It looks for the drones itself, which lets a pad on a moving station work where a drone looking for pads in its own chunks would miss it.
 *
 * <p>It charges a body standing on it too, in use or parked ({@link BodyCharge}), at a rate and price of its own, and before the drones.
 */
public class ChargingPadBlockEntity extends BlockEntity implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, com.voidreclaimer.machine.MachineGoggles.Readout, com.voidreclaimer.api.control.OwnedBlock {
    private static final String ENERGY = "energy";
    private static final String OWNER = "owner";
    /** Ticks between looks for drones. */
    private static final int LOOK_TICKS = BodyCharge.LOOK_TICKS;
    /** How high the pad's plate stands in its block, and the size of the room over it a body has to be in. */
    private static final double PLATE_TOP = 0.5, OVER_PLATE = 0.5;

    private final IEnergyStorage energy = new Energy();
    private int stored;
    private int charging;
    /** Whether a drone in reach waits for a charge this pad has too little power to give. */
    private boolean shortOfPower;
    /** How many bodies on it, in use or parked, it charged at its last look, and whether one there wanted a charge it had no power for. */
    private int bodies;
    private boolean bodyShort;
    /** What the client was last sent for the goggles, so an unchanged pad sends nothing. */
    private int sent = -1;
    /** The player who placed it, whose drones a computer here may give jobs to ({@link DroneJobs#notYours}); null for nobody. */
    @javax.annotation.Nullable
    private java.util.UUID owner;
    /** The strength a watch drone here last asked for ({@link #watch}), and the game tick it lapses after: not saved. */
    private int watchWanted;
    private long watchUntil = Long.MIN_VALUE;
    /** The strength the neighbours were last told; -1 until the first tick, so a pad that comes back from a save tells them once. */
    private int watchSignal = -1;

    public ChargingPadBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CHARGING_PAD.get(), pos, state);
    }

    /** The player who placed it, or empty: one placed by a machine, or before pads had owners (2026-11-14). */
    @Override
    public java.util.Optional<java.util.UUID> owner() {
        return java.util.Optional.ofNullable(owner);
    }

    /** Sets who placed it ({@link ChargingPadBlock#setPlacedBy}); {@code null} for nobody. */
    public void setOwner(@javax.annotation.Nullable java.util.UUID id) {
        owner = id;
        setChanged();
    }

    /** Forge Energy input; nothing can be taken out. */
    public IEnergyStorage energy() {
        return energy;
    }

    public int storedEnergy() {
        return stored;
    }

    public int energyCapacity() {
        return Config.HELPER_PAD_FE_BUFFER.get();
    }

    /** Forge Energy it uses each tick for each drone it charges. */
    public int energyPerTick() {
        return Config.HELPER_PAD_FE_PER_TICK.get();
    }

    /** How many drones it charged at its last look. */
    public int dronesCharging() {
        return charging;
    }

    /** How many bodies standing on it, a player's or a parked one, it charged at its last look. */
    public int bodiesCharging() {
        return bodies;
    }

    public double range() {
        return Config.HELPER_PAD_RANGE.get();
    }

    /** A right-click's line: its own for one drone, so it reads "1 drone charging", not "1 drones charging". */
    static MutableComponent stateLine(int stored, int capacity, int charging, long range) {
        return Component.translatable(charging == 1 ? "message.void_reclaimer.charging_pad.state_one" : "message.void_reclaimer.charging_pad.state",
                stored, capacity, charging, range);
    }

    /** The goggles' drones line: its own for one drone, so it reads "Charging 1 drone within 16 blocks". */
    static MutableComponent dronesLine(int charging, long range) {
        return Component.translatable(charging == 1 ? "goggles.void_reclaimer.charging_pad.drones_one" : "goggles.void_reclaimer.charging_pad.drones", charging, range);
    }

    /** What a right-click says. */
    public Component readout() {
        MutableComponent line = stateLine(stored, energyCapacity(), charging, (long) range()).withStyle(ChatFormatting.AQUA);
        bodyLine().ifPresent(body -> line.append(". ").append(body));
        return shortOfPower ? line.append(". ").append(shortLine()) : line;
    }

    /**
     * A watch drone at this pad asks for a redstone strength ({@link WatchSight#signal}), each second it watches. It lasts two seconds, so a
     * drone that stops watching (unlinked, gone, its chunk unloaded) lets the signal fall. The pad's own tick tells its neighbours.
     */
    public void watch(long gameTime, int strength) {
        watchWanted = Math.clamp(strength, 0, 15);
        watchUntil = gameTime + 2L * LOOK_TICKS;
    }

    /** The redstone strength this pad gives on every side: its watch drone's, 0 without one (the watch drone, PR 3, 2026-11-19). */
    public int watchSignal() {
        return Math.max(watchSignal, 0);
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, ChargingPadBlockEntity pad) {
        int signal = level.getGameTime() <= pad.watchUntil ? pad.watchWanted : 0;
        if (signal != pad.watchSignal) {
            pad.watchSignal = signal;
            // The pad ticks, so its neighbours' chunks are loaded: this loads nothing.
            level.updateNeighborsAt(pos, state.getBlock());
        }
        if (level.getGameTime() % LOOK_TICKS == 0) {
            pad.look((ServerLevel) level);
            int shown = java.util.Objects.hash(pad.stored / 100, pad.charging, pad.shortOfPower, pad.bodies, pad.bodyShort);
            if (shown != pad.sent) {
                pad.sent = shown;
                level.sendBlockUpdated(pos, state, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Create's goggles: power, drones and reach, in the lines {@link #goggleLines} gives. */
    @Override
    public boolean addToGoggleTooltip(java.util.List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        for (Component line : goggleLines()) {
            tooltip.add(Component.literal("    ").append(line));
        }
        return true;
    }

    /** The goggle lines without their title, for Jade, which has the block's name already. */
    @Override
    public void addMachineLines(java.util.List<Component> lines) {
        java.util.List<Component> all = goggleLines();
        lines.addAll(all.subList(1, all.size()));
    }

    /** Said while a drone waits for this pad's power: without it an empty pad says only that it charges nothing. */
    static MutableComponent shortLine() {
        return Component.translatable("goggles.void_reclaimer.charging_pad.short").withStyle(ChatFormatting.GOLD);
    }

    /** What it does for the bodies standing on it: charges them, or has no power to; empty with none there that wants a charge. */
    static java.util.Optional<MutableComponent> bodyLine(int bodies, boolean bodyShort) {
        if (bodies > 0) {
            return java.util.Optional.of(Component.translatable("goggles.void_reclaimer.charging_pad.body").withStyle(ChatFormatting.AQUA));
        }
        return bodyShort ? java.util.Optional.of(Component.translatable("goggles.void_reclaimer.charging_pad.body_short").withStyle(ChatFormatting.GOLD))
                : java.util.Optional.empty();
    }

    private java.util.Optional<MutableComponent> bodyLine() {
        return bodyLine(bodies, bodyShort);
    }

    /** The goggle lines: a title, then power, drones charging and reach, a body on it, and, short of power for a drone in reach, that. */
    public java.util.List<Component> goggleLines() {
        java.util.List<Component> lines = new java.util.ArrayList<>(java.util.List.of(
                Component.translatable("block.void_reclaimer.charging_pad"),
                com.voidreclaimer.energy.EnergyLine.goggles(stored, energyCapacity()),
                dronesLine(charging, (long) range()).withStyle(charging > 0 ? ChatFormatting.AQUA : ChatFormatting.GRAY)));
        bodyLine().ifPresent(lines::add);
        if (shortOfPower) {
            lines.add(shortLine());
        }
        return lines;
    }

    /** The client gets what the goggles show: the power and the drones. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        tag.putInt("charging", charging);
        tag.putBoolean("short", shortOfPower);
        tag.putInt("bodies", bodies);
        tag.putBoolean("body_short", bodyShort);
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    /**
     * The drones in reach of this pad, charged or not, the nearest first (a pad on a ship measures from where the ship has it): the ones a computer
     * at the pad may look at and give jobs to ({@link DroneJobs}).
     */
    public java.util.List<HelperDrone> dronesInReach(ServerLevel level) {
        Vec3 place = Ships.worldCentre(level, worldPosition);
        if (place == null) {
            return java.util.List.of();
        }
        double range = range();
        java.util.List<HelperDrone> near = new java.util.ArrayList<>(level.getEntitiesOfClass(HelperDrone.class, new AABB(place, place).inflate(range),
                drone -> drone.position().distanceToSqr(place) <= range * range));
        near.sort(java.util.Comparator.comparingDouble(drone -> drone.position().distanceToSqr(place)));
        return near;
    }

    /** The room just over the pad's plate, in the world wherever a ship has it: a body standing on the pad, or floating against it, is in it. */
    @javax.annotation.Nullable
    private AABB overPlate(ServerLevel level) {
        Vec3 middle = Ships.inWorld(level, worldPosition, Vec3.atLowerCornerWithOffset(worldPosition, 0.5, PLATE_TOP + OVER_PLATE / 2, 0.5));
        return middle == null ? null : AABB.ofSize(middle, OVER_PLATE, OVER_PLATE, OVER_PLATE);
    }

    /** Charges the bodies on the pad for a second, while its power lasts: a player's, or one parked there with nobody in it. */
    private void chargeBodies(ServerLevel level) {
        bodies = 0;
        bodyShort = false;
        AABB over = overPlate(level);
        double perSecond = Config.PAD_BODY_CHARGE.get();
        double price = Config.PAD_BODY_FE.get();
        if (over == null || perSecond <= 0.0) {
            return;
        }
        for (LivingEntity body : level.getEntitiesOfClass(LivingEntity.class, over,
                entity -> entity instanceof ServerPlayer || entity instanceof BodyHost host && host.role() == HostRole.SHELL)) {
            if (stored == 0 && price > 0.0) {
                bodyShort |= BodyCharge.wants(body);
                continue;
            }
            BodyCharge.Given given = body instanceof ServerPlayer player ? BodyCharge.give(player, worldPosition, perSecond, price, stored)
                    : BodyCharge.giveParked(body, worldPosition, perSecond, price, stored);
            if (given.energy() > 0f) {
                stored -= given.fe();
                bodies++;
            }
        }
        if (bodies > 0) {
            setChanged();
        }
    }

    private void look(ServerLevel level) {
        chargeBodies(level);
        Vec3 place = Ships.worldCentre(level, worldPosition);
        int cost = energyPerTick() * LOOK_TICKS;
        int served = 0;
        boolean waits = false;
        if (place != null) {
            double range = range();
            long until = level.getGameTime() + 2L * LOOK_TICKS;
            float charge = Config.HELPER_PAD_CHARGE.get().floatValue();
            for (HelperDrone drone : level.getEntitiesOfClass(HelperDrone.class, new AABB(place, place).inflate(range),
                    drone -> drone.position().distanceToSqr(place) <= range * range && drone.battery() < 1f)) {
                if (stored < cost) {
                    // One another pad charges doesn't wait for this one.
                    waits |= !drone.onPad(level.getGameTime());
                    continue;
                }
                if (drone.chargeFromPad(charge, until)) {
                    stored -= cost;
                    served++;
                }
            }
        }
        if (served > 0) {
            setChanged();
        }
        charging = served;
        shortOfPower = waits;
        if (place != null && stored >= cost) {
            ChargingPads.seen(level, worldPosition, place);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(ENERGY, stored);
        if (owner != null) {
            tag.putUUID(OWNER, owner);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stored = Math.max(0, tag.getInt(ENERGY));
        owner = tag.hasUUID(OWNER) ? tag.getUUID(OWNER) : null;
        // Only the client is sent this (getUpdateTag); a save has none, and the pad counts again at its next look.
        charging = Math.max(0, tag.getInt("charging"));
        shortOfPower = tag.getBoolean("short");
        bodies = Math.max(0, tag.getInt("bodies"));
        bodyShort = tag.getBoolean("body_short");
    }

    private final class Energy implements IEnergyStorage {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int accepted = Math.max(0, Math.min(maxReceive, energyCapacity() - stored));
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
