package com.voidreclaimer.machine;

import java.util.Collection;
import net.minecraft.core.BlockPos;

/**
 * A block entity whose fluid handler is one tank made of several blocks, each of which hands out a handler of its own for the whole of it.
 * Whoever adds up the tanks of a vessel asks this, or it would count one tank once a block.
 */
public interface SharedTank {
    /** The blocks its tank is made of, its own among them. */
    Collection<BlockPos> tankBlocks();
}
