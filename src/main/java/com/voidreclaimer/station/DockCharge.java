package com.voidreclaimer.station;

import com.voidreclaimer.energy.EnergyLine;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.ship.PropulsionThrusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Charges a held vessel from whatever gives Forge Energy at its holder, as {@link DockFill} fills its tanks: what is pushed in goes at once into
 * the vessel's own blocks of {@code #void_reclaimer:dock_charges}, never the station's, nor those of a ship docked to the vessel in turn. It
 * keeps no power, so what no block has room for stays where it was, and gives none out.
 *
 * <p>The batteries first, which are those that give power out again, then the others; of either, the nearest to the holder first. Each takes
 * what it takes from one source at a time; there is no rate but that. What a block of the vessel itself pushes at the holder is refused, or its
 * own battery would hand its power round through the station.
 */
public final class DockCharge {
    /** How long the goggles go on saying that power goes across. */
    private static final int SAID_TICKS = 40;

    /** What the power side of a holder does. */
    public enum State {
        STOPPED, IDLE, CHARGING, FULL, NO_BATTERY;

        /** Its goggles line, after {@code goggles.void_reclaimer.}; none for a stop, which {@link DockFill.State#STOPPED} says of both. */
        @Nullable
        String line() {
            return this == STOPPED ? null : "dock_charge." + name().toLowerCase(Locale.ROOT);
        }
    }

    /** What goes across, for the goggles and computers: the Forge Energy of the last second, and how much the vessel has in how much room. */
    public record Reading(State state, long rate, long stored, long capacity) {
        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("state", state.name());
            tag.putLong("rate", rate);
            tag.putLong("stored", stored);
            tag.putLong("capacity", capacity);
            return tag;
        }

        static Reading read(CompoundTag tag) {
            State state;
            try {
                state = State.valueOf(tag.getString("state"));
            } catch (IllegalArgumentException unknown) {
                state = State.IDLE;
            }
            return new Reading(state, tag.getLong("rate"), tag.getLong("stored"), tag.getLong("capacity"));
        }

        void lines(List<Component> lines) {
            if (state.line() != null) {
                MachineGoggles.say(lines, state == State.CHARGING || state == State.FULL ? ChatFormatting.AQUA : ChatFormatting.GRAY, state.line(), EnergyLine.grouped(rate));
            }
            if (capacity > 0) {
                MachineGoggles.say(lines, ChatFormatting.GRAY, "dock_charge.aboard", EnergyLine.grouped(stored), EnergyLine.grouped(capacity));
            }
        }
    }

    private final DockedShip docked;
    private final DockFill fill;
    private final DockRate rate = new DockRate();
    private long movedAt = Long.MIN_VALUE / 2;

    /** {@code fill} knows the vessel's blocks, when they are whole, and whether a computer stopped both. */
    DockCharge(DockedShip docked, DockFill fill) {
        this.docked = docked;
        this.fill = fill;
    }

    /** Nothing is held any more. */
    void clear() {
        movedAt = Long.MIN_VALUE / 2;
        rate.clear();
    }

    /** Puts {@code amount} into the vessel's blocks: how much of it they took, or would take. */
    int charge(ServerLevel level, int amount, boolean simulate) {
        if (amount <= 0 || !fill.takes(level)) {
            return 0;
        }
        List<IEnergyStorage> into = handlers(level);
        // The sort keeps the nearest first among those of one rank, and is done before any of them changes.
        into.sort(Comparator.comparing(IEnergyStorage::canExtract).reversed());
        int left = amount;
        for (IEnergyStorage battery : into) {
            if (left <= 0) {
                break;
            }
            left -= Math.clamp(battery.receiveEnergy(left, simulate), 0, left);
        }
        int moved = amount - left;
        if (!simulate && moved > 0) {
            movedAt = level.getGameTime();
            rate.add(movedAt, moved);
        }
        return moved;
    }

    /** What goes across now, for a vessel that is held. */
    Reading reading(ServerLevel level) {
        long now = level.getGameTime(), stored = 0, capacity = 0;
        for (IEnergyStorage battery : handlers(level)) {
            stored += battery.getEnergyStored();
            capacity += battery.getMaxEnergyStored();
        }
        State state = fill.isStopped() ? State.STOPPED
                : capacity <= 0 ? State.NO_BATTERY
                : now - movedAt < SAID_TICKS ? State.CHARGING
                : stored >= capacity ? State.FULL : State.IDLE;
        return new Reading(state, state == State.CHARGING ? rate.perSecond(now) : 0, stored, capacity);
    }

    /** The vessel's blocks that take power, each once however many blocks or faces it has, the nearest to the holder first. */
    private List<IEnergyStorage> handlers(ServerLevel level) {
        List<IEnergyStorage> found = new ArrayList<>();
        // A battery of several blocks hands out one object for all of them. Create Propulsion's joined thruster has one for each piece, all of them
        // the controller's store: counted once each, it would be said to take many times what it has room for, and a cable loses the rest.
        Set<IEnergyStorage> counted = Collections.newSetFromMap(new IdentityHashMap<>());
        for (BlockPos at : fill.batteries(level)) {
            // As it is now: since the look it can be broken, built over or unloaded.
            IEnergyStorage battery = level.isLoaded(at) && level.getBlockState(at).is(ModTags.DOCK_CHARGES)
                    && !PropulsionThrusters.isPart(level.getBlockEntity(at)) ? taking(level, at) : null;
            if (battery != null && counted.add(battery)) {
                found.add(battery);
            }
        }
        return found;
    }

    /** What the block at {@code at} takes power by: asked with no side, or else the first of its faces that takes any; null for none. */
    @Nullable
    private static IEnergyStorage taking(ServerLevel level, BlockPos at) {
        IEnergyStorage whole = level.getCapability(Capabilities.EnergyStorage.BLOCK, at, null);
        if (whole != null && whole.canReceive()) {
            return whole;
        }
        for (Direction side : Direction.values()) {
            IEnergyStorage face = level.getCapability(Capabilities.EnergyStorage.BLOCK, at, side);
            if (face != null && face.canReceive()) {
                return face;
            }
        }
        return null;
    }

    /** What a cable sees of a holder, one a face: a way in with no store of its own. */
    static final class Port implements IEnergyStorage {
        private final BlockEntity at;
        private final Supplier<DockedShip> held;
        @Nullable
        private final Direction side;

        private Port(BlockEntity at, Supplier<DockedShip> held, @Nullable Direction side) {
            this.at = at;
            this.held = held;
            this.side = side;
        }

        /** Those of the holder at {@code at}, whose vessel {@code held} gives, or null for nothing: a face's by its ordinal, then that of no face. */
        static Port[] of(BlockEntity at, Supplier<DockedShip> held) {
            Direction[] sides = Direction.values();
            Port[] ports = new Port[sides.length + 1];
            for (int i = 0; i < ports.length; i++) {
                ports[i] = new Port(at, held, i < sides.length ? sides[i] : null);
            }
            return ports;
        }

        static Port at(Port[] ports, @Nullable Direction side) {
            return ports[side == null ? ports.length - 1 : side.ordinal()];
        }

        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            DockedShip vessel = at.getLevel() instanceof ServerLevel && !at.isRemoved() ? held.get() : null;
            if (vessel == null || side != null && vessel.fill().isAboard(at.getBlockPos().relative(side))) {
                return 0;
            }
            return vessel.fill().charge().charge((ServerLevel) at.getLevel(), maxReceive, simulate);
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return 0;
        }

        @Override
        public int getMaxEnergyStored() {
            return 0;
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
