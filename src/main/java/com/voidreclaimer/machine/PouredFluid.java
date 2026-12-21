package com.voidreclaimer.machine;

import com.voidreclaimer.space.ZeroGravity;
import com.voidreclaimer.registry.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import org.joml.Vector3f;

/**
 * Our fluids poured into the world (a bucket, Create's open pipe end): in deep space, with no world-down gravity there
 * ({@link ZeroGravity#isZeroG(Level, BlockPos)}), a source stays one still block where it was poured and a flowing block drains away; anywhere
 * else (Ruined Earth, the Overworld, a Gravity Generator's upright field) they flow as water does. A gas (a fluid type lighter than air)
 * gives off faint glints of its own colour, part of its shimmer ({@link FluidLook}); the client calls the fluid's display tick for blocks
 * near the player, as it does for water's.
 */
public final class PouredFluid {
    private PouredFluid() {}

    /** Whether a fluid of ours at {@code pos} keeps still: there is nothing to pull it anywhere. */
    public static boolean stays(Level level, BlockPos pos) {
        return ZeroGravity.isZeroG(level, pos);
    }

    /** One glint at a random point inside a gas block, of the gas's colour lightened; nothing for a liquid. Client side only (a display tick). */
    static void glint(Level level, BlockPos pos, FluidState state, RandomSource random) {
        if (!state.getFluidType().isLighterThanAir()) {
            return;
        }
        for (ModFluids.Entry fluid : ModFluids.ALL) {
            if (fluid.type().get() == state.getFluidType()) {
                float[] colour = FluidLook.glintColour(fluid.tint());
                level.addParticle(new DustParticleOptions(new Vector3f(colour[0], colour[1], colour[2]), GLINT_SIZE),
                        pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble() * state.getOwnHeight(), pos.getZ() + random.nextDouble(),
                        0, 0, 0);
                return;
            }
        }
    }

    /** A glint's size, as a redstone dust particle's scale (redstone's own is 1). */
    static final float GLINT_SIZE = 0.5f;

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

        @Override
        protected void animateTick(Level level, BlockPos pos, FluidState state, RandomSource random) {
            glint(level, pos, state, random);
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

        @Override
        protected void animateTick(Level level, BlockPos pos, FluidState state, RandomSource random) {
            glint(level, pos, state, random);
        }
    }
}
