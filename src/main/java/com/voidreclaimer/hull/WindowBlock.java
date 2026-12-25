package com.voidreclaimer.hull;

import com.voidreclaimer.blockwear.WearingTransparent;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** The whole viewport, a cube of glass: beside others it is part of one wide window. */
public class WindowBlock extends WearingTransparent implements Window {
    public WindowBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState beside, Direction side) {
        return Window.hides(state, beside, side);
    }
}
