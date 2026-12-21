package com.voidreclaimer.helper;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;

/** What a ferry can move at a block: items, fluid (a Dust Tank's dust is one), both or neither. */
record Goods(boolean items, boolean fluid) {
    static final Goods NONE = new Goods(false, false);

    /** What the block at {@code pos} holds; nothing when its chunk is not loaded, so looking loads none ({@code helper/CLAUDE.md}). */
    static Goods at(Level level, BlockPos pos) {
        return !level.isLoaded(pos) ? NONE : new Goods(level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null) != null,
                level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null) != null);
    }

    boolean none() {
        return !items && !fluid;
    }

    /** Whether something could move between a block with these and one with {@code other}: items to items, or fluid to fluid. */
    boolean shares(Goods other) {
        return items && other.items || fluid && other.fluid;
    }
}
