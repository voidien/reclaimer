package com.voidreclaimer.blockwear;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.api.event.BlockWearEvent;
import com.voidreclaimer.api.event.BlockWornEvent;
import com.voidreclaimer.ship.motion.ShipEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Block wear, the one way any cause wears a block ({@link BlockWearStage#wear}): the event, then the new stage, or the block broken past
 * failing. Every cause (a crash, a debris rock, Earth's weather, G-force) comes through here (docs/design/plans.md, "Block wear and
 * repair").
 */
public final class BlockWear {
    private BlockWear() {}

    /**
     * The stage after {@code stage} wears by {@code stages}: {@link BlockWearStage#BROKEN} past {@link BlockWearStage#FAILING}, and
     * {@code stage} itself for none or fewer.
     */
    public static int after(int stage, int stages) {
        if (stages <= 0) {
            return stage;
        }
        long next = (long) stage + stages;
        return next > BlockWearStage.FAILING ? BlockWearStage.BROKEN : (int) next;
    }

    /**
     * A block's hardness to a crash at {@code stage}: each stage takes {@code softerPerStage} of its own hardness away, so a worn block
     * breaks sooner (a quarter a stage by default). Never below none; a hardness below none (unbreakable) is kept.
     */
    public static double softened(double hardness, int stage, double softerPerStage) {
        return hardness < 0.0 ? hardness : hardness * Math.max(0.0, 1.0 - softerPerStage * Math.max(stage, 0));
    }

    /**
     * How many stages a crash as hard as {@code hardest} wears a block as hard as {@code hardness} (softened already): none when the hit
     * would not break it; else one, and one more for each further {@code step} of the block's hardness the hit passes it by, up to one
     * past {@link BlockWearStage#FAILING}, which breaks any block.
     */
    public static int crashStages(double hardest, double hardness, double step) {
        if (hardness < 0.0 || hardest < hardness) {
            return 0;
        }
        int most = BlockWearStage.FAILING + 1;
        // A hit with no limit breaks anything, even a block as hard as that (infinity over infinity would be no number).
        if (hardness == 0.0 || hardest == Double.POSITIVE_INFINITY) {
            return most;
        }
        double further = Math.floor((hardest - hardness) / (Math.max(step, 1e-6) * hardness));
        return (int) Math.min(most, 1.0 + further);
    }

    /**
     * The crashes that wear a block as hard as {@code hardness} (softened already) at {@code stage}, for {@code debug blockwear}: how hard
     * a crash must be to wear it one stage, two, and so on, the last breaking it, at {@code step} ({@link #crashStages}). Empty for a block
     * no crash breaks (a hardness below none).
     */
    public static double[] crashLadder(double hardness, int stage, double step) {
        if (hardness < 0.0) {
            return new double[0];
        }
        double[] ladder = new double[Math.max(1, BlockWearStage.FAILING + 1 - Math.max(stage, 0))];
        for (int stages = 1; stages <= ladder.length; stages++) {
            ladder[stages - 1] = hardness * (1.0 + Math.max(step, 1e-6) * (stages - 1));
        }
        return ladder;
    }

    /** Whether {@code state} wears now: it has the stage, and block wear is on in the config. */
    public static boolean wearsNow(BlockState state) {
        return BlockWearStage.wears(state) && Config.BLOCK_WEAR_ENABLED.get();
    }

    /** {@code state}'s hardness to a crash: {@link #softened} by its stage when it wears now, its own otherwise. */
    public static double crashHardness(BlockState state, float hardness) {
        return wearsNow(state) ? softened(hardness, BlockWearStage.of(state), Config.BLOCK_WEAR_SOFTER_PER_STAGE.get()) : hardness;
    }

    /**
     * A crash as hard as {@code hardest} at {@code pos}, which it breaks (the caller has checked): a block that wears now wears instead,
     * by {@link #crashStages}, as the cause {@link BlockWearStage#CRASH} (and breaks past failing), and this returns true; for any other
     * block it returns false and the caller breaks it. A wear the event cancels leaves the block as it is.
     */
    public static boolean crash(ServerLevel level, BlockPos pos, double hardest) {
        return crash(level, pos, hardest, null);
    }

    /** {@link #crash(ServerLevel, BlockPos, double)}, by {@code by} (a body that rams it): a block worn past failing is broken by it. */
    public static boolean crash(ServerLevel level, BlockPos pos, double hardest, @javax.annotation.Nullable net.minecraft.world.entity.Entity by) {
        int stages = crashWear(level, pos, hardest);
        if (stages == 0) {
            return false;
        }
        wear(level, pos, stages, BlockWearStage.CRASH, by);
        return true;
    }

    /**
     * The stages a crash as hard as {@code hardest} wears the block at {@code pos}, which it breaks (the caller has checked): none when
     * the block does not wear now (the crash breaks it outright), else at least one ({@link #crashStages}). What {@link #crash} wears by,
     * and what {@code ShipCrashEvent} tells an addon before any {@code BlockWearEvent} listener changes it.
     */
    public static int crashWear(ServerLevel level, BlockPos pos, double hardest) {
        BlockState state = level.getBlockState(pos);
        if (!wearsNow(state)) {
            return 0;
        }
        double hardness = crashHardness(state, state.getDestroySpeed(level, pos));
        return Math.max(1, crashStages(hardest, hardness, Config.BLOCK_WEAR_CRASH_STEP.get()));
    }

    /** {@code state} at {@link BlockWearStage#WHOLE}: what a printer prints, whatever stage a plan saved (a print is new). */
    public static BlockState whole(BlockState state) {
        return BlockWearStage.wears(state) ? state.setValue(BlockWearStage.STAGE, BlockWearStage.WHOLE) : state;
    }

    /** See {@link BlockWearStage#mend}. */
    public static int mend(ServerLevel level, BlockPos pos, int stages, ResourceLocation cause) {
        if (!level.isLoaded(pos)) {
            return BlockWearStage.NOT_WORN;
        }
        BlockState state = level.getBlockState(pos);
        if (!BlockWearStage.wears(state) || state.getValue(BlockWearStage.STAGE) == BlockWearStage.WHOLE || stages <= 0) {
            return BlockWearStage.NOT_WORN;
        }
        // A handler that throws is logged once and the block is mended as if no addon had answered.
        com.voidreclaimer.api.event.BlockMendEvent event = ShipEvents.ask(new com.voidreclaimer.api.event.BlockMendEvent(level, pos.immutable(), state, cause,
                stages), "the block is mended as asked");
        // A listener that changed the block took over: mending the old state on top would undo what it did.
        if (level.getBlockState(pos) != state) {
            return BlockWearStage.NOT_WORN;
        }
        int stage = state.getValue(BlockWearStage.STAGE);
        int by = event == null ? stages : event.isCanceled() ? 0 : event.getStages();
        int next = Math.max(BlockWearStage.WHOLE, stage - Math.max(0, by));
        if (next == stage) {
            return BlockWearStage.NOT_WORN;
        }
        level.setBlock(pos, state.setValue(BlockWearStage.STAGE, next), Block.UPDATE_ALL);
        return next;
    }

    /** See {@link BlockWearStage#wear}. */
    public static int wear(ServerLevel level, BlockPos pos, int stages, ResourceLocation cause) {
        return wear(level, pos, stages, cause, null);
    }

    /**
     * {@link BlockWearStage#wear}, by {@code by}: a block worn past failing is broken by it, as {@code destroyBlock} names a breaker (its
     * loot's entity and the block-destroy game event's), so a body's crash breaks a block as it did before block wear.
     */
    public static int wear(ServerLevel level, BlockPos pos, int stages, ResourceLocation cause, @javax.annotation.Nullable net.minecraft.world.entity.Entity by) {
        // Never loads a chunk: an addon calling this for a far block gets "not worn".
        if (!level.isLoaded(pos)) {
            return BlockWearStage.NOT_WORN;
        }
        BlockState state = level.getBlockState(pos);
        if (!BlockWearStage.wears(state) || !Config.BLOCK_WEAR_ENABLED.get() || stages <= 0) {
            return BlockWearStage.NOT_WORN;
        }
        // A handler that throws is logged once and the block wears as if no addon had answered: a crash or a storm goes on.
        java.util.UUID ship = com.voidreclaimer.ship.Ships.idAt(level, pos);
        BlockWearEvent event = ShipEvents.ask(new BlockWearEvent(level, pos.immutable(), state, cause, stages, ship), "the block wears as asked");
        // A listener that changed the block (broke it, swapped it) took over: wearing the old state on top would undo what it did.
        if (level.getBlockState(pos) != state) {
            return BlockWearStage.NOT_WORN;
        }
        int stage = state.getValue(BlockWearStage.STAGE);
        int next = after(stage, event == null ? stages : event.isCanceled() ? 0 : event.getStages());
        if (next == stage) {
            return BlockWearStage.NOT_WORN;
        }
        if (next == BlockWearStage.BROKEN) {
            // Aboard a vessel it leaves its ghost, whole, to be put back (PR 6a).
            Ghosts.breakLeaving(level, pos, true, by);
        } else {
            level.setBlock(pos, state.setValue(BlockWearStage.STAGE, next), Block.UPDATE_ALL);
        }
        // What came of it, told: a handler that throws is logged once and the wear has been done.
        ShipEvents.ask(new BlockWornEvent(level, pos.immutable(), state, cause, ship, stage, next), "the wear is already done");
        return next;
    }
}
