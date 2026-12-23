package com.voidreclaimer.hull;

import com.voidreclaimer.VoidReclaimer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** What a click with a block in hand would set down, and where: what the outline of the next block shows (part-outline). */
public record NextPlaced(BlockPos pos, BlockState state) {
    /** Whether {@code stack} is a block of this mod: only those are outlined, other mods' blocks have their own ways of showing it. */
    public static boolean shows(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(VoidReclaimer.MOD_ID);
    }

    /** What the block in the hand of {@code asked} goes in as, by the rules the item itself places by; null when a click would place nothing. */
    @Nullable
    public static NextPlaced of(BlockPlaceContext asked) {
        if (!(asked.getItemInHand().getItem() instanceof BlockItem item) || !asked.canPlace()) {
            return null;
        }
        BlockPlaceContext context = item.updatePlacementContext(asked);
        BlockState state = context == null ? null : item.getBlock().getStateForPlacement(context);
        if (state == null) {
            return null;
        }
        BlockPos pos = context.getClickedPos();
        CollisionContext body = context.getPlayer() == null ? CollisionContext.empty() : CollisionContext.of(context.getPlayer());
        return state.canSurvive(context.getLevel(), pos) && context.getLevel().isUnobstructed(state, pos, body) ? new NextPlaced(pos, state) : null;
    }

    /** How far from a face's middle the points of the mark on a front stand. */
    private static final float MARK = 0.25f;

    /** The front of a block that has one, a thruster's nozzle or a machine's screen, when its outline {@code shape} is a whole cube and so can't tell; else null. */
    @Nullable
    public static Direction hiddenFront(BlockState state, VoxelShape shape) {
        if (!Block.isShapeFullBlock(shape)) {
            return null;
        }
        return state.getOptionalValue(BlockStateProperties.FACING).or(() -> state.getOptionalValue(BlockStateProperties.HORIZONTAL_FACING)).orElse(null);
    }

    /** The edges of a diamond on the middle of the face {@code front} of a block, six numbers each, 0 to 1 within the block. */
    public static float[] frontMark(Direction front) {
        Direction across = front.getAxis() == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
        Direction up = front.getAxis() == Direction.Axis.Y ? Direction.SOUTH : Direction.UP;
        Direction[] points = {across, up, across.getOpposite(), up.getOpposite()};
        float[] edges = new float[24];
        for (int i = 0; i < 8; i++) {
            Direction point = points[(i + 1) / 2 % 4];
            edges[i * 3] = 0.5f + front.getStepX() * 0.5f + point.getStepX() * MARK;
            edges[i * 3 + 1] = 0.5f + front.getStepY() * 0.5f + point.getStepY() * MARK;
            edges[i * 3 + 2] = 0.5f + front.getStepZ() * 0.5f + point.getStepZ() * MARK;
        }
        return edges;
    }
}
