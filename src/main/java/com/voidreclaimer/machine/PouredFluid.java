package com.voidreclaimer.machine;

import com.voidreclaimer.space.ZeroGravity;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;

/**
 * Our fluids poured into the world (a bucket, Create's open pipe end): in deep space, with no world-down gravity there
 * ({@link ZeroGravity#isZeroG(Level, BlockPos)}), a source stays one still block where it was poured and a flowing block drains away; anywhere
 * else (Ruined Earth, the Overworld, a Gravity Generator's upright field) they flow as water does.
 */
public final class PouredFluid {
    private PouredFluid() {}

    /** Whether a fluid of ours at {@code pos} keeps still: there is nothing to pull it anywhere. */
    public static boolean stays(Level level, BlockPos pos) {
        return ZeroGravity.isZeroG(level, pos);
    }

    /** A source block: still in zero-G, spreading as water does elsewhere. */
    public static final class Source extends BaseFlowingFluid.Source {
        public Source(Properties properties) {
            super(properties);
        }

        @Override
        public void tick(Level level, BlockPos pos, FluidState state) {
            if (!stays(level, pos)) {
                super.tick(level, pos, state);
            }
        }
    }

    /**
     * A flowing block: in zero-G nothing feeds it, so it drains at its next tick (a neighbour changing, Create draining it) or at a random
     * tick, whichever comes first; elsewhere it flows as water does.
     */
    public static final class Flowing extends BaseFlowingFluid.Flowing {
        public Flowing(Properties properties) {
            super(properties);
        }

        @Override
        public void tick(Level level, BlockPos pos, FluidState state) {
            if (stays(level, pos)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            } else {
                super.tick(level, pos, state);
            }
        }

        @Override
        protected boolean isRandomlyTicking() {
            return true;
        }

        @Override
        protected void randomTick(Level level, BlockPos pos, FluidState state, RandomSource random) {
            if (stays(level, pos)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }
}
