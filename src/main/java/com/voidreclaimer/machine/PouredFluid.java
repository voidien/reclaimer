package com.voidreclaimer.machine;

import com.voidreclaimer.registry.ModFluids;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.GravityFields;
import com.voidreclaimer.space.ModDimensions;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import org.joml.Vector3f;

/**
 * Our fluids poured into the world (a bucket, Create's open pipe end). In deep space, where no gravity field reaches ({@link #stays}), every
 * block of them keeps still, a source and a flowing block alike, and is noted ({@link HeldFluids}) so a field that comes on over it later
 * lets it settle. Inside any field, whichever way it pulls (a floor's, a wall's, a point's, a pushing one's, a big asteroid's own), and
 * everywhere outside deep space, they flow as water does: down the world's down, since a Minecraft fluid knows no other (the owner's
 * answer of 2026-12-22, fluid-any-field); aboard a ship, down the ship's own. A gas (a fluid type lighter than air) gives off faint glints of
 * its own colour, part of its shimmer ({@link FluidLook}); the client calls the fluid's display tick for blocks near the player, as it does
 * for water's.
 */
public final class PouredFluid {
    /** The highest level a fluid's own block has (8, falling): above it is what is left of a source something drained ({@link #drained}). */
    private static final int MOST_LEVEL = 8;

    private PouredFluid() {}

    /**
     * Whether a fluid of ours at {@code pos} keeps still: deep space, with no gravity field reaching it. A spinning ship's throw is no field.
     * A block aboard a ship is asked about where the ship has it now, for its own coordinates are Sable's plot, where no field reaches.
     */
    public static boolean stays(Level level, BlockPos pos) {
        if (!ModDimensions.isDeepSpace(level)) {
            return false;
        }
        Vec3 at = Vec3.atCenterOf(pos);
        SubLevel ship = Ships.shipAt(level, pos);
        if (ship != null) {
            at = ship.logicalPose().transformPosition(at);
        }
        return !GravityField.pulls(GravityFields.fieldsOnly(level, at));
    }

    /**
     * Whether the block at {@code pos} is what Create's open pipe end leaves of a source it drained: a block of a level no flow of the
     * fluid's own has (14), set down to dry up at its next tick. It dries up in zero-G too, where any other flowing block stays.
     */
    static boolean drained(BlockState state) {
        return state.hasProperty(LiquidBlock.LEVEL) && state.getValue(LiquidBlock.LEVEL) > MOST_LEVEL;
    }

    /**
     * A block of ours that nothing scheduled a tick for, at its random tick: where it may flow it gets a fluid tick. For what
     * {@link HeldFluids} does not see: a pool from before a restart, a field on a ship that moved over it, an asteroid's own field.
     */
    private static void wake(Level level, BlockPos pos, FluidState state) {
        if (!stays(level, pos)) {
            level.scheduleTick(pos, state.getType(), state.getType().getTickDelay(level));
        }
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

    /** A source block: still where no gravity field reaches, spreading as water does elsewhere. */
    public static final class Source extends BaseFlowingFluid.Source {
        public Source(Properties properties) {
            super(properties);
        }

        @Override
        public void tick(Level level, BlockPos pos, FluidState state) {
            if (!stays(level, pos)) {
                super.tick(level, pos, state);
            } else if (level instanceof ServerLevel server) {
                HeldFluids.hold(server, pos);
            }
        }

        @Override
        protected boolean isRandomlyTicking() {
            return true;
        }

        @Override
        protected void randomTick(Level level, BlockPos pos, FluidState state, RandomSource random) {
            wake(level, pos, state);
        }

        @Override
        protected void animateTick(Level level, BlockPos pos, FluidState state, RandomSource random) {
            glint(level, pos, state, random);
        }
    }

    /**
     * A flowing block: where no gravity field reaches it stays where it is, fed or not, until a field lets it settle; elsewhere it flows, and
     * dries up, as water does.
     */
    public static final class Flowing extends BaseFlowingFluid.Flowing {
        public Flowing(Properties properties) {
            super(properties);
        }

        @Override
        public void tick(Level level, BlockPos pos, FluidState state) {
            if (!stays(level, pos)) {
                super.tick(level, pos, state);
            } else if (drained(level.getBlockState(pos))) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            } else if (level instanceof ServerLevel server) {
                HeldFluids.hold(server, pos);
            }
        }

        @Override
        protected boolean isRandomlyTicking() {
            return true;
        }

        @Override
        protected void randomTick(Level level, BlockPos pos, FluidState state, RandomSource random) {
            wake(level, pos, state);
        }

        @Override
        protected void animateTick(Level level, BlockPos pos, FluidState state, RandomSource random) {
            glint(level, pos, state, random);
        }
    }
}
