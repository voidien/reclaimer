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
            source.sendSuccess(() -> Component.literal(named(state, pos) + " wore past failing and broke, dropping itself whole"), true);
            return BlockWearStage.BROKEN;
        }
        source.sendSuccess(() -> Component.literal(named(state, pos) + " is now " + NAMES[after]), true);
        return after;
    }

    private static String named(BlockState state, BlockPos pos) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()) + " at " + pos.toShortString();
    }
}
