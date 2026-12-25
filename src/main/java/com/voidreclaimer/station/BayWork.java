package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.blockwear.Ghosts;
import com.voidreclaimer.helper.RepairWork;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A Repair Bay's work on the vessel it holds (crash plan PR 8, bay-work; the owner's answers of 2026-12-18): its ghosts put back and its
 * cracks mended, {@code repairBay.blocksPerSecond} a second ({@link BayWorkRules.Pace}), each found by {@link RepairWork#next} over that
 * vessel alone and paid as a repair drone pays (a fifth of the block's worth in dust a stage, the block itself for a ghost, from the storage
 * and Dust Tanks round the bay block as the Fabricator reads its own) plus Forge Energy ({@link BayWorkRules#fePerBlock}), spent first and
 * refunded when the repair is refused. A place it could not work (a mod refused it, a player stepped in) is left {@link #SKIP_TICKS} and the
 * work goes on round it. When it has worked on the vessel, nothing is left and every chunk of the vessel's plot is loaded, it is done and
 * the bay lets go. Kept while the bay is loaded, never saved: a bay that loads works out again what is left.
 */
public final class BayWork {
    /** Ticks a place the bay could not work is left before it is tried again. */
    static final int SKIP_TICKS = 100;
    /** Ticks between looks for more work while none can be done now (none left, or none paid for). */
    static final int REST_TICKS = 10;
    /** Ticks between looks at whether the work is done: each counts the vessel's worn blocks afresh. */
    static final int DONE_LOOK = 20;
    /**
     * Ticks between those looks while nothing was done this hold: such a look can't find the work done (a vessel that came in with nothing
     * to repair stays held), it only says working or idle, so a big vessel held idle is not walked through every second (bay-idle-census).
     * New work is still found by the next look for work, every {@link #REST_TICKS}.
     */
    static final int IDLE_LOOK = 200;

    enum State {
        /** Not looked yet, or nothing can be done now and the vessel's plot is not wholly loaded. */
        IDLE,
        WORKING,
        /** Work is left the bay can't pay for: {@link #lack} or {@link #energyShort} says what. */
        SHORT
    }

    private final BayWorkRules.Pace pace = new BayWorkRules.Pace();
    private final Map<BlockPos, Long> skipped = new HashMap<>();
    @Nullable
    private UUID vessel;
    private State state = State.IDLE;
    private Optional<RepairWork.Lack> lack = Optional.empty();
    /** The Forge Energy a block costs, while the bay is short of it; 0 otherwise. */
    private int energyShort;
    private int mended;
    private int filled;
    /** What was left at the last look at whether it is done; -1 before one. */
    private int left = -1;
    private long doneLooked = Long.MIN_VALUE / 2;
    /** The looks at whether the work is done this hold (each counts what is left): for tests and readouts. */
    private int looks;
    private long restUntil = Long.MIN_VALUE / 2;
    /** The bay held nothing since the last tick's work: the next hold starts afresh, even of the same vessel. */
    private boolean released = true;

    /**
     * The bay holds nothing this tick: its next hold, even of the vessel it just let go, starts with nothing done, or a vessel repaired, let
     * go and back undamaged would be done again at once and never held until it thrusts. The counts stay readable until then.
     */
    void release() {
        released = true;
    }

    /** One tick's work on {@code ship}, held by {@code bay}. Whether the work is done: the bay then lets it go. */
    boolean tick(ServerLevel level, RepairBayBlockEntity bay, ServerSubLevel ship) {
        if (released || !ship.getUniqueId().equals(vessel)) {
            start(ship.getUniqueId());
        }
        long now = level.getGameTime();
        skipped.values().removeIf(until -> until <= now);
        pace.tick(Config.REPAIR_BAY_BLOCKS_PER_SECOND.get());
        if (now < restUntil) {
            return false;
        }
        BayShape.Box box = bay.box();
        int fe = BayWorkRules.fePerBlock(Config.REPAIR_BAY_FE_PER_BLOCK.get(), box == null ? 0 : box.longestSide());
        BlockPos pad = bay.getBlockPos();
        Predicate<BlockPos> out = leftOut(level, box, com.voidreclaimer.ship.Ships.shipAt(level, bay.getBlockPos()), ship);
        while (pace.ready()) {
            RepairWork.Look look = RepairWork.next(level, pad, ship, place -> skipped.containsKey(place) || out.test(place));
            if (look.job().isEmpty()) {
                restUntil = now + REST_TICKS;
                if (look.wants().isPresent()) {
                    shortOf(look.wants(), 0);
                    return false;
                }
                return nothingToDo(level, ship, now, out);
            }
            if (!bay.energy().spend(fe)) {
                shortOf(Optional.empty(), fe);
                restUntil = now + REST_TICKS;
                return false;
            }
            pace.take();
            RepairWork.Job job = look.job().get();
            boolean done = job.ghost() ? RepairWork.fill(level, pad, job.pos(), null) : RepairWork.mend(level, pad, job.pos(), BlockWearStage.BAY);
            if (done) {
                if (job.ghost()) {
                    filled++;
                } else {
                    mended++;
                }
                state = State.WORKING;
                lack = Optional.empty();
                energyShort = 0;
            } else {
                bay.energy().refund(fe);
                skipped.put(job.pos().immutable(), now + SKIP_TICKS);
            }
        }
        return false;
    }

    /**
     * Nothing can be done now: done when nothing is left, the whole plot was looked at and the bay did some work on it (a vessel that came
     * in with nothing to repair stays held until its flyer thrusts, as before the bay repaired), else working round what waits.
     */
    private boolean nothingToDo(ServerLevel level, ServerSubLevel ship, long now, Predicate<BlockPos> out) {
        lack = Optional.empty();
        energyShort = 0;
        if (now - doneLooked < (mended + filled > 0 ? DONE_LOOK : IDLE_LOOK)) {
            if (state == State.SHORT) {
                state = left > 0 ? State.WORKING : State.IDLE;
            }
            return false;
        }
        doneLooked = now;
        looks++;
        left = RepairWork.left(level, ship, out);
        boolean loaded = plotLoaded(level, ship);
        if (left == 0 && loaded && mended + filled > 0) {
            return true;
        }
        state = left > 0 ? State.WORKING : State.IDLE;
        return false;
    }

    private void shortOf(Optional<RepairWork.Lack> wants, int fe) {
        state = State.SHORT;
        lack = wants;
        energyShort = fe;
    }

    /**
     * Whether every chunk of {@code ship}'s plot that holds its blocks, and every place of its ghosts, is loaded: only then can nothing left
     * mean done. Sable keeps a plot chunk only within two blocks of a placed block, and its box is the union of those, so an empty corner of
     * an L-shaped vessel's box has no chunk at all and is never "loaded": only the plot's own chunks are asked (review, 2026-12-19).
     */
    static boolean plotLoaded(ServerLevel level, ServerSubLevel ship) {
        for (PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) {
            if (!level.hasChunk(holder.getPos().x, holder.getPos().z)) {
                return false;
            }
        }
        for (BlockPos place : Ghosts.places(level, ship.getUniqueId())) {
            if (!level.isLoaded(place)) {
                return false;
            }
        }
        return true;
    }

    /**
     * The ghosts of {@code ship} the bay leaves alone, by their place in its plot: one whose block would land outside the bay's box, or where
     * the world has a block (the frame's, or one built there), so a vessel put back never grows past the box or into a block
     * (bay-ghost-box); and one that can't reach the hull through ghosts the bay can put back (bay-unfillable-ghost), a ghost going back only
     * beside a block of its vessel. They are not counted as left either, so the bay can be done without them. A worn block is the vessel's
     * own, inside the box, and is never left out. The vessel's ghosts are read once, at the first ask.
     */
    public static Predicate<BlockPos> leftOut(ServerLevel level, @Nullable BayShape.Box box, @Nullable ServerSubLevel carrier, ServerSubLevel ship) {
        AABB room = box == null ? null : BayHoldRules.box(box);
        java.util.function.UnaryOperator<Vec3> toRoom = BayRoom.toRoom(carrier);
        Predicate<BlockPos> landsWrong = place -> {
            // In the room's frame: the world, or the carrier's plot for a bay aboard one, whose own blocks are what a ghost may not land in.
            Vec3 at = toRoom.apply(ship.logicalPose().transformPosition(Vec3.atCenterOf(place)));
            BlockPos cell = BlockPos.containing(at);
            return !room.contains(at) || !level.isLoaded(cell) || !level.getBlockState(cell).isAir();
        };
        AtomicReference<Map<BlockPos, BlockState>> ghosts = new AtomicReference<>();
        AtomicReference<Set<BlockPos>> reached = new AtomicReference<>();
        return place -> {
            if (room == null) {
                return false;
            }
            if (ghosts.get() == null) {
                ghosts.set(Ghosts.of(level, ship.getUniqueId()));
                reached.set(reached(level, ship.getUniqueId(), ghosts.get(), landsWrong));
            }
            return ghosts.get().containsKey(place) && !reached.get().contains(place);
        };
    }

    /**
     * The ghosts the bay can put back, now or once others are: each placeable, loaded, landing right, and beside a block of the vessel or
     * beside another such ghost, found outward from the hull.
     */
    private static Set<BlockPos> reached(ServerLevel level, java.util.UUID vessel, Map<BlockPos, BlockState> ghosts, Predicate<BlockPos> landsWrong) {
        Set<BlockPos> can = new HashSet<>();
        for (Map.Entry<BlockPos, BlockState> ghost : ghosts.entrySet()) {
            BlockPos place = ghost.getKey();
            if (level.isLoaded(place) && level.getBlockState(place).isAir() && RepairWork.placeable(level, vessel, place, ghost.getValue()) && !landsWrong.test(place)) {
                can.add(place);
            }
        }
        // The two halves of a door go back as one: one that can't, and neither can.
        can.removeIf(place -> {
            BlockPos first = Ghosts.firstHalf(place, ghosts.get(place));
            return first != null && ghosts.containsKey(first) && !can.contains(first);
        });
        can.removeIf(place -> {
            BlockPos second = Ghosts.secondHalf(place, ghosts.get(place));
            // A block of the vessel's own may stand in the second's place now, its ghost gone: the first can't go back then either.
            return second != null && (ghosts.containsKey(second) ? !can.contains(second)
                    : landsWrong.test(second) || !level.isLoaded(second) || !level.getBlockState(second).isAir());
        });
        Set<BlockPos> reached = new HashSet<>();
        ArrayDeque<BlockPos> next = new ArrayDeque<>();
        for (BlockPos place : can) {
            for (Direction side : Direction.values()) {
                BlockPos by = place.relative(side);
                if (!ghosts.containsKey(by) && level.isLoaded(by) && !level.getBlockState(by).isAir()) {
                    reached.add(place);
                    next.add(place);
                    break;
                }
            }
        }
        while (!next.isEmpty()) {
            BlockPos place = next.poll();
            for (Direction side : Direction.values()) {
                BlockPos by = place.relative(side);
                if (can.contains(by) && reached.add(by)) {
                    next.add(by);
                }
            }
        }
        return reached;
    }

    /** A new hold: nothing done, nothing skipped. */
    private void start(@Nullable UUID ship) {
        vessel = ship;
        released = false;
        skipped.clear();
        state = State.IDLE;
        lack = Optional.empty();
        energyShort = 0;
        mended = 0;
        filled = 0;
        left = -1;
        doneLooked = Long.MIN_VALUE / 2;
        restUntil = Long.MIN_VALUE / 2;
        looks = 0;
    }

    /** A new hold now, between ticks (a computer's {@code start()}): nothing done, so its status reads afresh at once. */
    void restart() {
        start(null);
    }

    State state() {
        return state;
    }

    Optional<RepairWork.Lack> lack() {
        return lack;
    }

    int energyShort() {
        return energyShort;
    }

    int mended() {
        return mended;
    }

    int filled() {
        return filled;
    }

    int left() {
        return left;
    }

    int skipped() {
        return skipped.size();
    }

    int looks() {
        return looks;
    }
}
