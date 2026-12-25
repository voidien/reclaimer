package com.voidreclaimer.hull;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A viewport of any kind: the whole one, the shaped one and the pane. Windows in one plane read as one, with steel round the outer edge only
 * ({@code client/render/WindowModel}), so what a window is made of is known by this and never by its block.
 */
public interface Window {
    static boolean is(BlockState state) {
        return state.getBlock() instanceof Window;
    }

    /** Whether the window beside {@code state} covers all of its side {@code side}, so that nothing is to be seen there: glass against glass. */
    static boolean hides(BlockState state, BlockState beside, Direction side) {
        return is(beside) && !Shapes.joinIsNotEmpty(face(state, side), face(beside, side.getOpposite()), BooleanOp.ONLY_FIRST);
    }

    private static VoxelShape face(BlockState state, Direction side) {
        return state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).getFaceShape(side);
    }
}
