package com.voidreclaimer.dust;

import com.voidreclaimer.registry.ModBlocks;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Dust through a Create hose pulley, kind and all (the owner's answer of 2026-12-22, n1221i-dust-pour-hose). Create's pulley keeps its own
 * search, pace and tank; it knows a fluid by the fluid alone, without the kind, so four small mixins ({@code CreateHose*Mixin}) tell it the
 * kind of a pool it drains, set the pool it pours with its kind, and keep it from the ways it swallows a fluid or makes one from nothing,
 * which are fine for water and would lose or make dust: a lake too big to count, a pull into a tank that holds something else.
 */
public final class DustHose {
    private DustHose() {}

    /** A Create draining behaviour, asked for the pool it would pull next. */
    public interface Puller {
        /** The pool at the head of the pulley's queue as a bucket of dust of its kind; empty when another block is, or a pool with no kind. */
        FluidStack void_reclaimer$nextPool();
    }

    /** A Create filling behaviour, told the kind of the dust it is about to pour. */
    public interface Pourer {
        void void_reclaimer$pourKind(@Nullable ResourceLocation kind);
    }

    /** Whether {@code fluid} is dust, of whatever kind. */
    public static boolean isDust(@Nullable Fluid fluid) {
        return fluid != null && fluid == DustFluid.SOURCE.get();
    }

    /** Whether the block at {@code pos} is a pool that was never given a kind (a {@code /setblock}): it gives nothing, so it is passed over. */
    public static boolean isKindless(Level level, BlockPos pos) {
        return DustPour.isPool(level, pos) && DustPour.take(level, pos, true).isEmpty();
    }

    /**
     * Whether a pulley whose tank holds {@code held} may pull up {@code next}, asked for {@code wanted} (null for anything): only when both
     * are that same dust. Create takes the block first and looks after, and drops what does not match.
     */
    public static boolean mayPull(FluidStack held, FluidStack next, @Nullable FluidStack wanted) {
        return (held.isEmpty() || FluidStack.isSameFluidSameComponents(held, next)) && (wanted == null || FluidStack.isSameFluidSameComponents(wanted, next));
    }

    /** Makes the pool just set at {@code pos} one of {@code kind}; false when none stands there (nothing can be set past the world's floor). */
    public static boolean poured(Level level, BlockPos pos, ResourceLocation kind) {
        if (level.getBlockState(pos).is(ModBlocks.DUST_POOL.get()) && level.getBlockEntity(pos) instanceof DustPoolBlockEntity pool) {
            pool.setKind(kind);
            return true;
        }
        return false;
    }
}
