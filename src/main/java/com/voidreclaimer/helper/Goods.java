package com.voidreclaimer.helper;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;

/** What a ferry can move at a block: items, fluid (a Dust Tank's dust is one), both or neither. */
record Goods(boolean items, boolean fluid) {
    static final Goods NONE = new Goods(false, false);

    /** What a ferry can bring to the block at {@code pos}; nothing when its chunk is not loaded, so looking loads none ({@code helper/CLAUDE.md}). */
    static Goods at(Level level, BlockPos pos) {
        return !level.isLoaded(pos) ? NONE : new Goods(level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null) != null,
                level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null) != null);
    }

    /** What a ferry can take from the block at {@code pos}: as {@link #at}, less the fluid of one that only lets it through, a Docking Clamp's to its ship. */
    static Goods from(Level level, BlockPos pos) {
        Goods goods = at(level, pos);
        return goods.fluid && level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null).getTanks() == 0 ? new Goods(goods.items, false) : goods;
    }

    boolean none() {
        return !items && !fluid;
    }

    /** Whether something could move from a block with these to one with {@code other}: items to items, or fluid to fluid. */
    boolean shares(Goods other) {
        return items && other.items || fluid && other.fluid;
    }
}
