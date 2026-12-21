package com.voidreclaimer.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;

/**
 * The block of one of our fluids poured into the world: water's block, with what the fluid does to whatever is in it ({@link FluidTouch})
 * and, for Nebulite Propellant, catching fire beside fire or lava and burning away (the owner's answer of 2026-12-21, n1221h-fluid-touch).
 */
public class PouredFluidBlock extends LiquidBlock {
    private final FluidTouch touch;
    private final boolean ignites;

    public PouredFluidBlock(FlowingFluid fluid, Properties properties, FluidTouch touch, boolean ignites) {
        super(fluid, properties);
        this.touch = touch;
        this.ignites = ignites;
    }

    /** What this fluid does to whatever is in it. */
    public FluidTouch touch() {
        return touch;
    }

    /** Whether this fluid catches fire beside fire or lava. */
    public boolean ignites() {
        return ignites;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        touch.touch(state, level, pos, entity);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        burnIfLit(level, pos);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbor, neighborPos, movedByPiston);
        burnIfLit(level, pos);
    }

    /** Ticks between one block of a burning pool and the next. */
    static final int BURN_STEP = 2;

    /**
     * A fluid that ignites, beside fire or lava, burns: it becomes fire (which, with nothing to hold it in the void, goes out at once, as
     * vanilla fire does), and each block of the same fluid beside it burns {@link #BURN_STEP} ticks later ({@link #tick}), so a pool burns
     * through block by block whether or not the fire stays.
     */
    private void burnIfLit(Level level, BlockPos pos) {
        if (!ignites || level.isClientSide || !level.getBlockState(pos).is(this) || !lit(level, pos)) {
            return;
        }
        burn((ServerLevel) level, pos);
    }

    /** A block a burning neighbour set alight: it burns, whatever is beside it now. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (ignites && state.is(this)) {
            burn(level, pos);
        }
    }

    private void burn(ServerLevel level, BlockPos pos) {
        level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
        level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.01);
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (level.isLoaded(next) && level.getBlockState(next).is(this)) {
                level.scheduleTick(next, this, BURN_STEP);
            }
        }
    }

    /** Whether fire or lava is beside {@code pos}, in a loaded chunk (none is loaded for this). */
    static boolean lit(Level level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos at = pos.relative(side);
            if (!level.isLoaded(at)) {
                continue;
            }
            BlockState beside = level.getBlockState(at);
            if (beside.is(BlockTags.FIRE) || beside.getFluidState().is(FluidTags.LAVA)) {
                return true;
            }
        }
        return false;
    }
}
