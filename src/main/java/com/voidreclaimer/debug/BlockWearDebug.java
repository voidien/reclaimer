package com.voidreclaimer.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * {@code /void_reclaimer debug blockwear <pos> [set <stage> | wear <stages>]} (block wear, build order step 7): what stage a block is
 * at; {@code set} puts it at a stage straight away (no event, nothing breaks); {@code wear} wears it as anything else does, through
 * {@link BlockWearStage#wear} and its event, as the cause {@code void_reclaimer:command}. Aboard a vessel, the position is in the
 * vessel's own blocks. With no position, each acts on the block the player looks at ({@link #looked}), aboard a vessel too, and
 * {@code area <radius> <stage|random>} sets every block that wears round it ({@link #area}; the owner's idea n1117k-blockwear-look).
 */
public final class BlockWearDebug {
    private static final String[] NAMES = {"whole", "worn", "damaged", "failing"};
    /** How far the forms with no position look for a block, in blocks. */
    public static final double LOOK_REACH = 64.0;
    /** The widest {@code area}, in blocks round the looked-at block. */
    public static final int MOST_RADIUS = 8;
    /** {@link #area}'s stage for a stage of each block's own, picked at random. */
    public static final int RANDOM = -1;

    private BlockWearDebug() {}

    /**
     * The block the command's player looks at, within {@link #LOOK_REACH}. Aboard a vessel Sable hands the hit back in the vessel's own
     * blocks, the position the other forms take. Empty, with the reason sent, when the source is no player or the look meets no block.
     */
    public static java.util.Optional<BlockPos> looked(CommandSourceStack source) {
        if (!(source.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)) {
            source.sendFailure(Component.literal("only a player looks at a block: give its position"));
            return java.util.Optional.empty();
        }
        net.minecraft.world.phys.HitResult hit = player.pick(LOOK_REACH, 1f, false);
        if (!(hit instanceof net.minecraft.world.phys.BlockHitResult block) || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) {
            source.sendFailure(Component.literal("look at a block within " + (int) LOOK_REACH + " blocks, or give its position"));
            return java.util.Optional.empty();
        }
        return java.util.Optional.of(block.getBlockPos());
    }

    /**
     * {@code debug blockwear area <radius> <stage|random>}: puts every block that wears within {@code radius} of {@code middle} (a ball,
     * in the vessel's own blocks aboard one) at {@code stage}, or with {@link #RANDOM} each at a stage of its own from {@code random}, as
     * {@link #set} does: no event, and nothing breaks. A block in a chunk that isn't loaded is passed over. Returns how many it set.
     */
    public static int area(CommandSourceStack source, BlockPos middle, int radius, int stage, net.minecraft.util.RandomSource random) {
        ServerLevel level = source.getLevel();
        int[] atStage = new int[BlockWearStage.FAILING + 1];
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-radius, -radius, -radius), middle.offset(radius, radius, radius))) {
            if (pos.distSqr(middle) > (double) radius * radius || !level.isLoaded(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (!BlockWearStage.wears(state)) {
                continue;
            }
            int to = stage == RANDOM ? random.nextInt(BlockWearStage.FAILING + 1) : stage;
            level.setBlock(pos, state.setValue(BlockWearStage.STAGE, to), Block.UPDATE_ALL);
            atStage[to]++;
        }
        int set = java.util.Arrays.stream(atStage).sum();
        StringBuilder line = new StringBuilder(set + " blocks that wear within " + radius + " of " + middle.toShortString() + " set");
        if (set > 0) {
            line.append(":");
            for (int each = 0; each < atStage.length; each++) {
                line.append(each == 0 ? " " : ", ").append(atStage[each]).append(" ").append(NAMES[each]);
            }
        }
        String said = line.toString();
        source.sendSuccess(() -> Component.literal(said), true);
        return set;
    }

    /** The block's stage; 0 for one that doesn't wear. */
    public static int show(CommandSourceStack source, BlockPos pos) {
        BlockState state = source.getLevel().getBlockState(pos);
        if (!BlockWearStage.wears(state)) {
            source.sendFailure(Component.literal(named(state, pos) + " does not wear"));
            return 0;
        }
        int stage = BlockWearStage.of(state);
        String off = Config.BLOCK_WEAR_ENABLED.get() ? "" : "; block wear is off in the config (blockWear.enabled)";
        source.sendSuccess(() -> Component.literal(named(state, pos) + ": " + NAMES[stage] + " (" + stage + " of " + BlockWearStage.FAILING + ")" + off),
                false);
        String crash = crashLine(source.getLevel(), pos, state);
        source.sendSuccess(() -> Component.literal(crash), false);
        String ticks = tickLine(source.getLevel(), pos);
        source.sendSuccess(() -> Component.literal(ticks), false);
        return stage;
    }

    /** {@code debug blockwear}'s third line: whether the block random ticks now, and if not why, as {@code debug randomtick} reads it. */
    public static String tickLine(ServerLevel level, BlockPos pos) {
        return RandomTickReadout.wearLine(RandomTickReadout.read(level, pos));
    }

    /**
     * {@code debug blockwear}'s second line (the owner's idea n1117k-blockwear-hit): the block's hardness to a crash at its stage, and how
     * hard a crash must be to wear it each stage until it breaks ({@link com.voidreclaimer.blockwear.BlockWear#crashLadder}). Aboard a
     * vessel, also how fast that vessel, at its mass, must hit something for each ({@link com.voidreclaimer.body.CrashRules#speedFor}): a
     * vessel's crash wears its own blocks as hard as what it meets. So {@code softerPerStage} and {@code crashStageStep} can be tuned
     * without flying decks into each other.
     */
    public static String crashLine(ServerLevel level, BlockPos pos, BlockState state) {
        float own = state.getDestroySpeed(level, pos);
        if (own < 0f) {
            return "To a crash: unbreakable";
        }
        if (state.is(com.voidreclaimer.registry.ModBlocks.CRASH_PROOF)) {
            return "To a crash: crash proof (#void_reclaimer:crash_proof), never hit";
        }
        double hardness = com.voidreclaimer.blockwear.BlockWear.crashHardness(state, own);
        double[] ladder = com.voidreclaimer.blockwear.BlockWear.wearsNow(state)
                ? com.voidreclaimer.blockwear.BlockWear.crashLadder(hardness, BlockWearStage.of(state), Config.BLOCK_WEAR_CRASH_STEP.get())
                : new double[] {hardness};
        StringBuilder line = new StringBuilder("To a crash: hardness " + number(hardness) + " (its own " + number(own) + ", "
                + number(100.0 * Config.BLOCK_WEAR_SOFTER_PER_STAGE.get()) + "% softer a stage); a crash of ");
        for (int rung = 0; rung < ladder.length; rung++) {
            line.append(rung == 0 ? "" : ", ").append(number(ladder[rung]))
                    .append(rung == ladder.length - 1 ? " breaks it" : " wears it " + (rung + 1) + (rung == 0 ? " stage" : " stages"));
        }
        dev.ryanhcode.sable.sublevel.ServerSubLevel ship = com.voidreclaimer.ship.Ships.shipAt(level, pos);
        if (ship != null) {
            double mass = ship.getMassTracker() == null ? com.voidreclaimer.ship.ShipCrash.NO_MASS : ship.getMassTracker().getMass();
            double safe = Config.CRASH_SAFE_SPEED.get();
            line.append("; this vessel (mass ").append(number(mass)).append(") hitting something at ");
            for (int rung = 0; rung < ladder.length; rung++) {
                line.append(rung == 0 ? "" : " / ").append(number(com.voidreclaimer.body.CrashRules.speedFor(ladder[rung], mass, safe)));
            }
            line.append(" blocks a second");
        }
        return line.toString();
    }

    /**
     * {@code debug blockwear [<pos>] hit <hardness>} (the owner's idea n1117k-blockwear-hit): a crash as hard as {@code hardest} at the
     * block, through {@link com.voidreclaimer.ship.ShipCrash#hit} as a vessel's crash hits it (its event, then a block that wears wears by
     * {@link com.voidreclaimer.blockwear.BlockWear#crashStages} and any other breaks), when it is hard enough to reach the block at all;
     * says what came of it. The event's speed is 0. Returns 1 when the block changed.
     */
    public static int hit(CommandSourceStack source, BlockPos pos, double hardest) {
        ServerLevel level = source.getLevel();
        BlockState state = level.getBlockState(pos);
        float own = state.getDestroySpeed(level, pos);
        double hardness = com.voidreclaimer.blockwear.BlockWear.crashHardness(state, own);
        String miss = state.isAir() ? "nothing is there" : own < 0f ? "it is unbreakable"
                : state.is(com.voidreclaimer.registry.ModBlocks.CRASH_PROOF) ? "it is crash proof"
                : hardness > hardest ? "a crash of " + number(hardest) + " is softer than it, " + number(hardness) : null;
        if (miss != null) {
            source.sendFailure(Component.literal(named(state, pos) + " is not hit: " + miss));
            return 0;
        }
        com.voidreclaimer.ship.ShipCrash.hit(level, pos, 0.0, hardest);
        BlockState after = level.getBlockState(pos);
        String came = after == state ? "a ShipCrashEvent or BlockWearEvent listener kept it as it was"
                : !after.is(state.getBlock()) ? "it broke"
                : BlockWearStage.wears(after) ? "it is now " + NAMES[BlockWearStage.of(after)] : "it is now " + after;
        source.sendSuccess(() -> Component.literal(named(state, pos) + " hit by a crash of " + number(hardest) + ": " + came), true);
        return after == state ? 0 : 1;
    }

    private static String number(double value) {
        return String.format(java.util.Locale.ROOT, "%.2f", value);
    }

    /** Puts the block at {@code stage}: no event, and nothing breaks. */
    public static int set(CommandSourceStack source, BlockPos pos, int stage) {
        ServerLevel level = source.getLevel();
        BlockState state = level.getBlockState(pos);
        if (!BlockWearStage.wears(state)) {
            source.sendFailure(Component.literal(named(state, pos) + " does not wear"));
            return 0;
        }
        level.setBlock(pos, state.setValue(BlockWearStage.STAGE, stage), Block.UPDATE_ALL);
        source.sendSuccess(() -> Component.literal(named(state, pos) + " set to " + NAMES[stage]), true);
        return stage + 1;
    }

    /** Wears the block by {@code stages}, as anything else would: the event first, and past failing it breaks. */
    public static int wear(CommandSourceStack source, BlockPos pos, int stages) {
        ServerLevel level = source.getLevel();
        BlockState state = level.getBlockState(pos);
        int after = BlockWearStage.wear(level, pos, stages, BlockWearStage.COMMAND);
        if (after == BlockWearStage.NOT_WORN) {
            String why = !BlockWearStage.wears(state) ? "it does not wear"
                    : !Config.BLOCK_WEAR_ENABLED.get() ? "block wear is off in the config (blockWear.enabled)"
                    : "a BlockWearEvent listener cancelled it or left it no stages";
            source.sendFailure(Component.literal(named(state, pos) + " did not wear: " + why));
            return 0;
        }
        if (after == BlockWearStage.BROKEN) {
            // Broken from failing it drops what a failing block drops (a plate by its share, PR 5a), and aboard a vessel leaves a ghost (PR 6a).
            source.sendSuccess(() -> Component.literal(named(state, pos) + " wore past failing and broke, dropping what a failing block drops"), true);
            return BlockWearStage.BROKEN;
        }
        source.sendSuccess(() -> Component.literal(named(state, pos) + " is now " + NAMES[after]), true);
        return after;
    }

    private static String named(BlockState state, BlockPos pos) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()) + " at " + pos.toShortString();
    }

    /**
     * {@code debug ghosts}: each vessel of this level that keeps ghosts (block wear PR 6a), by the first eight characters of its id, with
     * how many and, for those standing, the first few places and blocks. Looking drops the ghosts whose place is filled or that no
     * longer reach a block of their vessel, as any look does.
     */
    public static int ghosts(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        var counts = com.voidreclaimer.blockwear.Ghosts.counts(level);
        if (counts.isEmpty()) {
            source.sendSuccess(() -> Component.literal("No ghosts in " + level.dimension().location()), false);
            return 0;
        }
        int all = 0;
        for (var vessel : counts.keySet()) {
            // Read only: what a look would drop is said, not dropped, so why a ghost goes can be seen before it goes.
            var verdicts = com.voidreclaimer.blockwear.Ghosts.verdicts(level, vessel);
            for (String line : ghostLines(vessel.toString().substring(0, 8), verdicts)) {
                source.sendSuccess(() -> Component.literal(line), false);
            }
            all += (int) verdicts.stream().filter(com.voidreclaimer.blockwear.Ghosts.Verdict::standing).count();
        }
        return all;
    }

    /** The most ghosts a ship's lines name one by one. */
    static final int GHOSTS_NAMED = 6;

    /**
     * {@code debug ghosts}' lines for one ship: how many ghosts of each verdict and how many kept, then the first {@link #GHOSTS_NAMED},
     * each with its place, its block when it stands, and its verdict.
     */
    public static java.util.List<String> ghostLines(String ship, java.util.List<com.voidreclaimer.blockwear.Ghosts.Verdict> verdicts) {
        java.util.Map<String, Integer> byVerdict = new java.util.LinkedHashMap<>();
        for (String verdict : java.util.List.of(com.voidreclaimer.blockwear.Ghosts.STANDING, com.voidreclaimer.blockwear.Ghosts.FILLED,
                com.voidreclaimer.blockwear.Ghosts.CUT_OFF, com.voidreclaimer.blockwear.Ghosts.HALVED,
                com.voidreclaimer.blockwear.Ghosts.UNSEEN, com.voidreclaimer.blockwear.Ghosts.UNREAD)) {
            byVerdict.put(verdict, 0);
        }
        verdicts.forEach(ghost -> byVerdict.merge(ghost.verdict(), 1, Integer::sum));
        java.util.List<String> lines = new java.util.ArrayList<>();
        lines.add("ship " + ship + ": " + verdicts.size() + " ghosts kept: " + byVerdict.get(com.voidreclaimer.blockwear.Ghosts.STANDING) + " standing, "
                + byVerdict.get(com.voidreclaimer.blockwear.Ghosts.FILLED) + " filled, " + byVerdict.get(com.voidreclaimer.blockwear.Ghosts.CUT_OFF)
                + " cut off, " + byVerdict.get(com.voidreclaimer.blockwear.Ghosts.HALVED) + " half blocks, " + byVerdict.get(com.voidreclaimer.blockwear.Ghosts.UNSEEN) + " where the ship isn't loaded, "
                + byVerdict.get(com.voidreclaimer.blockwear.Ghosts.UNREAD) + " that can't be read");
        verdicts.stream().limit(GHOSTS_NAMED).forEach(ghost -> lines.add("  " + ghost.pos().toShortString()
                + (ghost.standing() ? " " + BuiltInRegistries.BLOCK.getKey(ghost.state().getBlock()) : "") + ": " + ghost.verdict()));
        return lines;
    }

    /** {@code debug ghosts clear}: forgets every ghost of every vessel in this level. */
    public static int clearGhosts(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        var vessels = java.util.List.copyOf(com.voidreclaimer.blockwear.Ghosts.counts(level).keySet());
        vessels.forEach(vessel -> com.voidreclaimer.blockwear.Ghosts.forget(level, vessel));
        source.sendSuccess(() -> Component.literal("Forgot the ghosts of " + vessels.size() + " ships"), true);
        return vessels.size();
    }
}
