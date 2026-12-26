package com.voidreclaimer.station;

import com.simibubi.create.content.fluids.tank.BoilerData;
import com.voidreclaimer.dust.DustFluidHandler;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.machine.SharedTank;
import com.voidreclaimer.mixin.LevelChunkInvoker;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.ship.PropulsionThrusters;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Fills the tanks of a held vessel from a pipe at whatever holds it: a Docking Clamp, a Docking Collar or a Hangar Cradle, each a
 * {@link DockHolder}. What a pipe pushes in goes at once into the vessel's own tanks, wherever they stand aboard, and only those: blocks of
 * {@code #void_reclaimer:dock_fills} that this holder holds, never the station's, nor those of a ship docked to the vessel in turn. It keeps
 * no fluid, so what no tank has room for stays in the pipe, and nothing can be drawn out.
 *
 * <p>Dust goes into the Dust Tanks before any other. Of the rest, the tanks that already hold some of the fluid are filled first, then the
 * empty ones; of any of these, the nearest to the holder first. Where they stand is looked up at most once in {@link #LOOK_TICKS}, not at every push; what each has room for is asked every time.
 *
 * <p>Nothing goes in for the first {@link #SETTLE_TICKS} after the vessel's blocks were moved: a tank of several blocks hands out its pieces then.
 *
 * <p>Power goes across the same way, by {@link DockCharge}, which asks this for the vessel's blocks, when they are whole and the stop.
 */
public final class DockFill {
    /** Ticks a look for the vessel's tanks is good for: one built or loaded aboard meanwhile is filled after that. */
    static final int LOOK_TICKS = 20;
    /**
     * Ticks the vessel's tanks must have run, after its blocks were set in the station or the holder was loaded, before any is filled. Each
     * block entity is a new one then. A tank of several blocks, Create's or one that TFMG or Create Propulsion made of it, lands whole
     * ({@code ship/MovedTanks}), but until its first tick each of its blocks hands out an empty tank of its own, and what went into that would
     * be gone. The rest is to spare: it was for tanks that came apart as they moved. A Create Propulsion thruster of several blocks stays whole.
     */
    static final int SETTLE_TICKS = 5;
    private static final int SECOND = 20;
    /** How long the goggles go on saying what the last push came to. */
    private static final int SAID_TICKS = 40;
    /** What a tank is asked for to know whether it takes a fluid at all. */
    private static final int BUCKET = 1000;

    /** What the pipe side of a holder does. */
    public enum State {
        STOPPED, IDLE, FILLING, FULL, NO_TANK;

        /** Its goggles line, after {@code goggles.void_reclaimer.}: what fluid and how much of it a second go in where it names them. */
        String line() {
            return "dock_fill." + name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * What goes across, for the goggles and computers: the last fluid pushed in while this vessel is held (empty for none yet), the millibuckets
     * of it that went across in a second, and how much of it the vessel has in how much room, over the tanks that hold it or would take it; and
     * the same of power.
     */
    public record Reading(State state, FluidStack fluid, int rate, long stored, long capacity, DockCharge.Reading power) {
        CompoundTag save(HolderLookup.Provider registries) {
            CompoundTag tag = new CompoundTag();
            tag.putString("state", state.name());
            tag.put("fluid", fluid.saveOptional(registries));
            tag.putInt("rate", rate);
            tag.putLong("stored", stored);
            tag.putLong("capacity", capacity);
            tag.put("power", power.save());
            return tag;
        }

        static Reading read(CompoundTag tag, HolderLookup.Provider registries) {
            State state;
            try {
                state = State.valueOf(tag.getString("state"));
            } catch (IllegalArgumentException unknown) {
                state = State.IDLE;
            }
            return new Reading(state, FluidStack.parseOptional(registries, tag.getCompound("fluid")), tag.getInt("rate"), tag.getLong("stored"), tag.getLong("capacity"),
                    DockCharge.Reading.read(tag.getCompound("power")));
        }

        void lines(List<Component> lines) {
            ChatFormatting style = switch (state) {
                case STOPPED, NO_TANK -> ChatFormatting.GOLD;
                case IDLE -> ChatFormatting.GRAY;
                case FILLING, FULL -> ChatFormatting.AQUA;
            };
            MachineGoggles.say(lines, style, state.line(), fluid.getHoverName(), rate);
            if (!fluid.isEmpty() && capacity > 0) {
                MachineGoggles.say(lines, ChatFormatting.GRAY, "dock_fill.aboard", fluid.getHoverName(), stored, capacity);
            }
            power.lines(lines);
        }
    }

    /** Where the vessel's tanks are, and its blocks that take power, each the nearest to the holder first. */
    private record Parts(List<BlockPos> tanks, List<BlockPos> batteries) {
        static final Parts NONE = new Parts(List.of(), List.of());
    }

    private final DockedShip docked;
    private final DockCharge charge;
    /** Stopped by a computer. Saved with the holder; one saved before there was a stop is not stopped. */
    private boolean stopped;

    /** The vessel's blocks, to look one up in, and where its tanks and batteries are, as of {@link #lookedAt}; null until asked for again. */
    @Nullable
    private Set<BlockPos> cells;
    @Nullable
    private Parts parts;
    private long lookedAt;
    /** Whether they have had their {@link #SETTLE_TICKS}, and since when they run; -1 for not known to. */
    private boolean settled;
    private long runningSince = -1;

    /** The last fluid pushed in, one millibucket of it, and when some went across and when none did. */
    private FluidStack fluid = FluidStack.EMPTY;
    private long movedAt = Long.MIN_VALUE / 2;
    private long refusedAt = Long.MIN_VALUE / 2;
    private final DockRate rate = new DockRate();
    @Nullable
    private Reading said;
    private long saidAt;

    DockFill(DockedShip docked) {
        this.docked = docked;
        this.charge = new DockCharge(docked, this);
    }

    /** The same for power. */
    DockCharge charge() {
        return charge;
    }

    /** The holder's blocks changed: another vessel, none, or this one with fewer or moved blocks. */
    void forget() {
        cells = null;
        parts = null;
        said = null;
        settled = false;
        runningSince = -1;
        if (!docked.isDocked()) {
            fluid = FluidStack.EMPTY;
            movedAt = refusedAt = Long.MIN_VALUE / 2;
            rate.clear();
            charge.clear();
        }
    }

    boolean isStopped() {
        return stopped;
    }

    /** Whether it changed. */
    boolean setStopped(boolean stop) {
        boolean changes = stopped != stop;
        stopped = stop;
        said = null;
        return changes;
    }

    /** Puts {@code resource} into the vessel's tanks: how much of it they took, or would take. */
    int fill(ServerLevel level, FluidStack resource, IFluidHandler.FluidAction action) {
        if (resource.isEmpty() || !takes(level)) {
            return 0;
        }
        List<IFluidHandler> into = handlers(level);
        // The sort keeps the nearest first among those of one rank, and is done before any of them changes.
        into.sort(Comparator.comparingInt(tank -> rank(tank, resource)));
        int left = resource.getAmount();
        for (IFluidHandler tank : into) {
            if (left <= 0) {
                break;
            }
            left -= tank.fill(resource.copyWithAmount(left), action);
        }
        int moved = resource.getAmount() - left;
        note(level.getGameTime(), resource, moved, action);
        return moved;
    }

    /** Whether anything goes in now: not stopped, a vessel held that stays so, and its blocks whole. */
    boolean takes(ServerLevel level) {
        return !stopped && docked.isHeldNow(level) && settled(level);
    }

    /**
     * Whether the vessel's tanks and batteries are whole again after a move. Counted from the first push that finds them all running, not from the move: a
     * chunk of the station's plot, just made or just loaded, may run no block entity for a good while.
     */
    private boolean settled(ServerLevel level) {
        if (!settled) {
            long now = level.getGameTime();
            Parts aboard = parts(level);
            if (!Stream.concat(aboard.tanks().stream(), aboard.batteries().stream()).allMatch(at -> !level.isLoaded(at) || ((LevelChunkInvoker) level.getChunkAt(at)).void_reclaimer$isTicking(at))) {
                runningSince = -1;
            } else if (runningSince < 0 || now < runningSince) {
                runningSince = now;
            } else {
                settled = now - runningSince >= SETTLE_TICKS;
            }
        }
        return settled;
    }

    private void note(long now, FluidStack resource, int moved, IFluidHandler.FluidAction action) {
        boolean same = FluidStack.isSameFluidSameComponents(fluid, resource);
        if (moved == 0) {
            // A second pipe with something no tank takes does not hide what does go across.
            if (same || now - movedAt >= SAID_TICKS) {
                fluid = resource.copyWithAmount(1);
                refusedAt = now;
            }
        } else if (action.execute()) {
            if (!same) {
                fluid = resource.copyWithAmount(1);
            }
            movedAt = now;
            rate.add(now, moved);
        }
    }

    /** What goes across now; null while nothing is held. */
    @Nullable
    Reading reading(ServerLevel level) {
        if (!docked.isHeldNow(level)) {
            return null;
        }
        long now = level.getGameTime(), stored = 0, capacity = 0;
        if (!fluid.isEmpty()) {
            for (IFluidHandler tank : handlers(level)) {
                int at = tankFor(tank, fluid);
                if (at >= 0) {
                    stored += tank.getFluidInTank(at).getAmount();
                    capacity += tank.getTankCapacity(at);
                }
            }
        }
        State state = stopped ? State.STOPPED
                : now - refusedAt < SAID_TICKS && refusedAt > movedAt ? capacity > 0 ? State.FULL : State.NO_TANK
                : now - movedAt < SAID_TICKS ? State.FILLING : State.IDLE;
        return new Reading(state, fluid, state == State.FILLING ? (int) Math.min(Integer.MAX_VALUE, rate.perSecond(now)) : 0, stored, capacity, charge.reading(level));
    }

    /** {@link #reading}, worked out at most once a second: for the goggles, which are asked far more often. */
    @Nullable
    Reading said(ServerLevel level) {
        long now = level.getGameTime();
        if (said == null || now < saidAt || now - saidAt >= SECOND || !docked.isHeldNow(level)) {
            said = reading(level);
            saidAt = now;
        }
        return said;
    }

    /** Which tanks go first: a Dust Tank, which takes nothing but dust, then one that holds some of {@code what} already, then the others. */
    private static int rank(IFluidHandler tank, FluidStack what) {
        return tank instanceof DustFluidHandler ? 0 : tankWith(tank, what) >= 0 ? 1 : 2;
    }

    /** Which of {@code tank}'s tanks holds some of {@code what}, or -1. */
    private static int tankWith(IFluidHandler tank, FluidStack what) {
        for (int i = 0; i < tank.getTanks(); i++) {
            FluidStack in = tank.getFluidInTank(i);
            if (!in.isEmpty() && FluidStack.isSameFluidSameComponents(in, what)) {
                return i;
            }
        }
        return -1;
    }

    /** Which of {@code tank}'s tanks holds some of {@code what} or, with none, is empty and would; -1 when it takes none of it. */
    private static int tankFor(IFluidHandler tank, FluidStack what) {
        int with = tankWith(tank, what);
        for (int i = 0; with < 0 && i < tank.getTanks(); i++) {
            if (tank.getFluidInTank(i).isEmpty() && tank.isFluidValid(i, what) && tank.fill(what.copyWithAmount(BUCKET), IFluidHandler.FluidAction.SIMULATE) > 0) {
                return i;
            }
        }
        return with;
    }

    /** The vessel's tanks, each once however many blocks it is made of, the nearest to its holder first. */
    private List<IFluidHandler> handlers(ServerLevel level) {
        List<IFluidHandler> found = new ArrayList<>();
        // Create's tanks hand out one object for all their blocks.
        Set<IFluidHandler> counted = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<BlockPos> covered = new HashSet<>();
        for (BlockPos at : parts(level).tanks()) {
            // As it is now: since the look it can be broken, built over or unloaded.
            if (covered.contains(at) || !level.isLoaded(at) || !level.getBlockState(at).is(ModTags.DOCK_FILLS)) {
                continue;
            }
            IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, at, null);
            // A tank that is a steam engine's boiler keeps nothing: it would swallow water for ever.
            if (tank == null || tank instanceof BoilerData.BoilerFluidHandler || PropulsionThrusters.isPart(level.getBlockEntity(at)) || !counted.add(tank)) {
                continue;
            }
            if (level.getBlockEntity(at) instanceof SharedTank shared) {
                covered.addAll(shared.tankBlocks());
            }
            found.add(tank);
        }
        return found;
    }

    /** Where the vessel's blocks that take power stand, the nearest to its holder first. */
    List<BlockPos> batteries(ServerLevel level) {
        return parts(level).batteries();
    }

    /** Whether the block at {@code pos}, in the station's plot, is one of the vessel's, or of a ship docked to it. */
    boolean isAboard(BlockPos pos) {
        return cells().contains(pos);
    }

    private Set<BlockPos> cells() {
        if (cells == null) {
            cells = new HashSet<>(docked.blocks());
        }
        return cells;
    }

    /** As of at most {@link #LOOK_TICKS} ago. */
    private Parts parts(ServerLevel level) {
        long now = level.getGameTime();
        if (parts == null || now < lookedAt || now - lookedAt >= LOOK_TICKS) {
            parts = look(level);
            lookedAt = now;
        }
        return parts;
    }

    private Parts look(ServerLevel level) {
        BlockPos holder = docked.holderPos();
        ServerSubLevel station = Ships.shipAt(level, holder);
        if (station == null) {
            return Parts.NONE;
        }
        Set<BlockPos> aboard = cells();
        List<BlockPos> tanks = new ArrayList<>(), batteries = new ArrayList<>();
        // What came docked to the vessel is among its blocks here, and is another vessel.
        Set<BlockPos> others = new HashSet<>();
        for (BlockEntity entity : Ships.entitiesOf(level, station)) {
            if (!aboard.contains(entity.getBlockPos())) {
                continue;
            }
            if (entity instanceof DockHolder other) {
                others.addAll(other.dockedShip().blocks());
            }
            if (entity.getBlockState().is(ModTags.DOCK_FILLS)) {
                tanks.add(entity.getBlockPos().immutable());
            }
            if (entity.getBlockState().is(ModTags.DOCK_CHARGES)) {
                batteries.add(entity.getBlockPos().immutable());
            }
        }
        return new Parts(nearest(tanks, others, holder), nearest(batteries, others, holder));
    }

    /** {@code found} without {@code others}, the nearest to {@code holder} first. */
    private static List<BlockPos> nearest(List<BlockPos> found, Set<BlockPos> others, BlockPos holder) {
        return found.stream().filter(at -> !others.contains(at))
                .sorted(Comparator.<BlockPos>comparingDouble(at -> at.distSqr(holder)).thenComparing(Comparator.naturalOrder())).toList();
    }

    /** What a pipe sees of a holder: a way in with no tank of its own. */
    static final class Pipe implements IFluidHandler {
        private final BlockEntity at;
        private final Supplier<DockedShip> held;

        /** {@code held} gives what the holder at {@code at} holds, or null for nothing. */
        Pipe(BlockEntity at, Supplier<DockedShip> held) {
            this.at = at;
            this.held = held;
        }

        @Override
        public int getTanks() {
            return 0;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return 0;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return true;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            DockedShip vessel = at.getLevel() instanceof ServerLevel && !at.isRemoved() ? held.get() : null;
            return vessel == null ? 0 : vessel.fill().fill((ServerLevel) at.getLevel(), resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }
}
