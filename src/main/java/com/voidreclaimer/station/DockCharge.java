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
import java.util.function.Predicate;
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
 * keeps no power, so what no block has room for stays where it was.
 *
 * <p>Turned round ({@link DockFill#isOut}) it gives power out and takes none: out of the batteries alone, the nearest first, so a Helm, a Bunk or a
 * thruster keeps what it has. As it never does both, no power goes round through it.
 *
 * <p>The batteries first, which are those that give power out again, then the others; of either, the nearest to the holder first. Each takes
 * what it takes from one source at a time; there is no rate but that. What a block of the vessel itself pushes at the holder or asks of it is
 * refused, or its own battery would hand its power round through the station.
 */
public final class DockCharge {
    /** How long the goggles go on saying that power goes across. */
    private static final int SAID_TICKS = 40;

    /** What the power side of a holder does. */
    public enum State {
        STOPPED, IDLE, CHARGING, FULL, NO_BATTERY,
        /** Only turned round: power goes out, or there is none to. */
        UNLOADING, EMPTY;

        /**
         * Its goggles line, after {@code goggles.void_reclaimer.}, turned round for {@code out}; none for a stop, which
         * {@link DockFill.State#STOPPED} says of both.
         */
        @Nullable
        String line(boolean out) {
            return this == STOPPED ? null : "dock_charge." + name().toLowerCase(Locale.ROOT) + (out && (this == IDLE || this == NO_BATTERY) ? "_out" : "");
        }
    }

    /** What goes across, for the goggles and computers: the Forge Energy of the last second, and how much the vessel has in how much room; turned round, its batteries alone. */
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

        void lines(List<Component> lines, boolean out) {
            if (state.line(out) != null) {
                MachineGoggles.say(lines, state == State.CHARGING || state == State.FULL || state == State.UNLOADING ? ChatFormatting.AQUA : ChatFormatting.GRAY, state.line(out), EnergyLine.grouped(rate));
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

    /** Whether there is a battery to take power out of now. */
    boolean gives(ServerLevel level) {
        return fill.gives(level) && !handlers(level).isEmpty();
    }

    /** Takes up to {@code amount} out of the vessel's batteries: how much left them, or would. */
    int drain(ServerLevel level, int amount, boolean simulate) {
        if (amount <= 0 || !fill.gives(level)) {
            return 0;
        }
        int left = amount;
        for (IEnergyStorage battery : handlers(level)) {
            if (left <= 0) {
                break;
            }
            left -= Math.clamp(battery.extractEnergy(left, simulate), 0, left);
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
                : fill.isOut() ? now - movedAt < SAID_TICKS ? State.UNLOADING : stored <= 0 ? State.EMPTY : State.IDLE
                : now - movedAt < SAID_TICKS ? State.CHARGING
                : stored >= capacity ? State.FULL : State.IDLE;
        return new Reading(state, state == State.CHARGING || state == State.UNLOADING ? rate.perSecond(now) : 0, stored, capacity);
    }

    /** The vessel's blocks that take power or, turned round, its batteries; each once however many blocks or faces it has, the nearest to the holder first. */
    private List<IEnergyStorage> handlers(ServerLevel level) {
        List<IEnergyStorage> found = new ArrayList<>();
        // A battery of several blocks hands out one object for all of them. Create Propulsion's joined thruster has one for each piece, all of them
        // the controller's store: counted once each, it would be said to take many times what it has room for, and a cable loses the rest.
        Set<IEnergyStorage> counted = Collections.newSetFromMap(new IdentityHashMap<>());
        for (BlockPos at : fill.batteries(level)) {
            // As it is now: since the look it can be broken, built over or unloaded.
            IEnergyStorage battery = level.isLoaded(at) && level.getBlockState(at).is(ModTags.DOCK_CHARGES)
                    && !PropulsionThrusters.isPart(level.getBlockEntity(at)) ? store(level, at, fill.isOut() ? IEnergyStorage::canExtract : IEnergyStorage::canReceive) : null;
            if (battery != null && counted.add(battery)) {
                found.add(battery);
            }
        }
        return found;
    }

    /** What the block at {@code at} takes or gives power by, as {@code does} asks: asked with no side, or else the first of its faces that does; null for none. */
    @Nullable
    private static IEnergyStorage store(ServerLevel level, BlockPos at, Predicate<IEnergyStorage> does) {
        IEnergyStorage whole = level.getCapability(Capabilities.EnergyStorage.BLOCK, at, null);
        if (whole != null && does.test(whole)) {
            return whole;
        }
        for (Direction side : Direction.values()) {
            IEnergyStorage face = level.getCapability(Capabilities.EnergyStorage.BLOCK, at, side);
            if (face != null && does.test(face)) {
                return face;
            }
        }
        return null;
    }

    /** Whether {@code energy} is a holder's: no store, though turned round it shows what the vessel's batteries hold. */
    public static boolean isDock(@Nullable IEnergyStorage energy) {
        return energy instanceof Port;
    }

    /** What a cable sees of a holder, one a face: a way in with no store of its own or, turned round, a way out that shows what the vessel's batteries hold. */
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

        /** What it holds, on the server; null for nothing. */
        @Nullable
        private DockedShip vessel() {
            return at.getLevel() instanceof ServerLevel && !at.isRemoved() ? held.get() : null;
        }

        /** Whether a block of {@code vessel} itself is at this face. */
        private boolean isAt(DockedShip vessel) {
            return side != null && vessel.fill().isAboard(at.getBlockPos().relative(side));
        }

        /** The way across to what it holds; null for nothing, and for a face that a block of the vessel itself is at. */
        @Nullable
        private DockCharge across() {
            DockedShip vessel = vessel();
            return vessel == null || isAt(vessel) ? null : vessel.fill().charge();
        }

        private boolean isOut() {
            return ((DockHolder) at).dockedShip().fill().isOut();
        }

        /** What the batteries hold in how much room, while they give; null when none does. */
        @Nullable
        private Reading giving() {
            DockCharge across = across();
            return across == null || !across.gives((ServerLevel) at.getLevel()) ? null : across.reading((ServerLevel) at.getLevel());
        }

        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            DockCharge across = across();
            return across == null ? 0 : across.charge((ServerLevel) at.getLevel(), maxReceive, simulate);
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            DockCharge across = across();
            return across == null ? 0 : across.drain((ServerLevel) at.getLevel(), maxExtract, simulate);
        }

        @Override
        public int getEnergyStored() {
            Reading giving = giving();
            return giving == null ? 0 : (int) Math.min(Integer.MAX_VALUE, giving.stored());
        }

        @Override
        public int getMaxEnergyStored() {
            Reading giving = giving();
            return giving == null ? 0 : (int) Math.min(Integer.MAX_VALUE, giving.capacity());
        }

        /**
         * By the way the holder is turned and not by what it holds now: a Crafts &amp; Additions connector asks once, as it is placed, and keeps to
         * the answer.
         */
        @Override
        public boolean canExtract() {
            DockedShip vessel = isOut() ? vessel() : null;
            return isOut() && (vessel == null || !isAt(vessel));
        }

        /** Never while it {@link #canExtract}: a wire that finds both would trade the same power back and forth. */
        @Override
        public boolean canReceive() {
            return !isOut();
        }
    }
}
