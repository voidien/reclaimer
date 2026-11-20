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
 * vessel's own blocks.
 */
public final class BlockWearDebug {
    private static final String[] NAMES = {"whole", "worn", "damaged", "failing"};

    private BlockWearDebug() {}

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
        return stage;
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
                com.voidreclaimer.blockwear.Ghosts.CUT_OFF, com.voidreclaimer.blockwear.Ghosts.UNSEEN, com.voidreclaimer.blockwear.Ghosts.UNREAD)) {
            byVerdict.put(verdict, 0);
        }
        verdicts.forEach(ghost -> byVerdict.merge(ghost.verdict(), 1, Integer::sum));
        java.util.List<String> lines = new java.util.ArrayList<>();
        lines.add("ship " + ship + ": " + verdicts.size() + " ghosts kept: " + byVerdict.get(com.voidreclaimer.blockwear.Ghosts.STANDING) + " standing, "
                + byVerdict.get(com.voidreclaimer.blockwear.Ghosts.FILLED) + " filled, " + byVerdict.get(com.voidreclaimer.blockwear.Ghosts.CUT_OFF)
                + " cut off, " + byVerdict.get(com.voidreclaimer.blockwear.Ghosts.UNSEEN) + " where the ship isn't loaded, "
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
