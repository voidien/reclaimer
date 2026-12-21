package com.voidreclaimer.dust;

import com.voidreclaimer.registry.ModBlocks;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Dust let out of an open Create pipe end and taken back up (the {@code CreateOpenPipeDustMixin}): Create's own pour and drain make a
 * world block from the fluid alone and a fluid stack from the block alone, which would lose the kind both ways. A whole bucket of dust
 * (1,000 mB, 10 dust) pours as one {@link DustPoolBlock} where the block there is replaceable and holds no fluid; a pool drains back
 * whole, with its kind. A pool with no kind gives nothing back.
 */
public final class DustPour {
    /** A pool holds one bucket. */
    public static final int POOL_MB = 1000;

    private DustPour() {}

    /** Whether {@code stack} pours as a pool at {@code pos}, and when not {@code simulate}, pours it; a stack that is not dust is not ours. */
    public static boolean pour(Level level, BlockPos pos, FluidStack stack, boolean simulate) {
        Optional<ResourceLocation> kind = DustFluid.kindOf(stack);
        if (kind.isEmpty() || !level.isLoaded(pos)) {
            return false;
        }
        BlockState there = level.getBlockState(pos);
        if (!there.canBeReplaced() || !there.getFluidState().isEmpty()) {
            return false;
        }
        if (simulate) {
            return true;
        }
        // Create calls this for the whole bucket it collected, never for less.
        if (stack.getAmount() < POOL_MB) {
            return false;
        }
        level.setBlock(pos, ModBlocks.DUST_POOL.get().defaultBlockState(), 3);
        if (level.getBlockEntity(pos) instanceof DustPoolBlockEntity pool) {
            pool.setKind(kind.get());
        }
        return true;
    }

    /** Whether the block at {@code pos} is a pool of ours, which only this drains. */
    public static boolean isPool(Level level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockState(pos).is(ModBlocks.DUST_POOL.get());
    }

    /** The pool at {@code pos} as a bucket of dust of its kind, taken away unless {@code simulate}; empty when there is none or it has no kind. */
    public static FluidStack take(Level level, BlockPos pos, boolean simulate) {
        if (!isPool(level, pos) || !(level.getBlockEntity(pos) instanceof DustPoolBlockEntity pool) || pool.kind() == null) {
            return FluidStack.EMPTY;
        }
        FluidStack taken = DustFluid.stack(pool.kind(), DustFluid.dust(POOL_MB));
        if (!simulate) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
        return taken;
    }
}
