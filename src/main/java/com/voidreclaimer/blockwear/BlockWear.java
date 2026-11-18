package com.voidreclaimer.blockwear;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.api.event.BlockWearEvent;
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

    /** See {@link BlockWearStage#wear}. */
    public static int wear(ServerLevel level, BlockPos pos, int stages, ResourceLocation cause) {
        BlockState state = level.getBlockState(pos);
        if (!BlockWearStage.wears(state) || !Config.BLOCK_WEAR_ENABLED.get() || stages <= 0) {
            return BlockWearStage.NOT_WORN;
        }
        // A handler that throws is logged once and the block wears as if no addon had answered: a crash or a storm goes on.
        BlockWearEvent event = ShipEvents.ask(new BlockWearEvent(level, pos.immutable(), state, cause, stages), "the block wears as asked");
        int stage = state.getValue(BlockWearStage.STAGE);
        int next = after(stage, event == null ? stages : event.isCanceled() ? 0 : event.getStages());
        if (next == stage) {
            return BlockWearStage.NOT_WORN;
        }
        if (next == BlockWearStage.BROKEN) {
            level.destroyBlock(pos, true);
            return BlockWearStage.BROKEN;
        }
        level.setBlock(pos, state.setValue(BlockWearStage.STAGE, next), Block.UPDATE_ALL);
        return next;
    }
}
