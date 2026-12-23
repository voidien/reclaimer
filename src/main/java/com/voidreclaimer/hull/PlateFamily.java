package com.voidreclaimer.hull;

import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A block of the hull that comes in shapes: the whole block, the shaped one, and the shapes it has, in the order the shape wheel shows them. One
 * item stands for both ({@link PlateItem}), so every shape costs one and gives one back.
 *
 * @param stairs the stairs block a plain plate goes in as when stairs are picked, or null for a family without. It keeps an item of its own and
 *               breaks into that: one plate's worth, for stairs cost a plate or more and no recipe takes them back
 */
public record PlateFamily(Supplier<? extends Block> block, Supplier<? extends Block> shaped, @Nullable Supplier<? extends Block> stairs, List<PlateShape> shapes) {
    public static final PlateFamily WIRED_PLATE = new PlateFamily(ModBlocks.WIRED_HULL_PLATE, ModBlocks.WIRED_HULL_PLATE_SHAPED, null, PlateShape.CUT);
    public static final PlateFamily LAMP = new PlateFamily(ModBlocks.HULL_LAMP, ModBlocks.HULL_LAMP_SHAPED, null, PlateShape.SLOPING);
    public static final PlateFamily VIEWPORT = new PlateFamily(ModBlocks.VIEWPORT, ModBlocks.VIEWPORT_SHAPED, null, PlateShape.SLOPING);

    /** A grade or paint of plain plate, in every shape. */
    public static PlateFamily of(ModBlocks.HullSet set) {
        return new PlateFamily(set.block(), set.shaped(), set.stairs(), PlateShape.PLATE);
    }

    /** A grade of Cover Frame, in every shape but stairs. */
    public static PlateFamily of(ModBlocks.FrameSet set) {
        return new PlateFamily(set.block(), set.shaped(), null, PlateShape.CUT);
    }

    /** The family {@code state} is of, whole, shaped or as stairs; null for any other block. */
    @Nullable
    public static PlateFamily of(BlockState state) {
        if (state.getBlock() instanceof StairBlock) {
            for (ModBlocks.HullSet set : ModBlocks.HULL.values()) {
                if (state.is(set.stairs().get())) {
                    return of(set);
                }
            }
            return null;
        }
        return state.getBlock().asItem() instanceof PlateItem item && (state.is(item.family().block().get()) || state.is(item.family().shaped().get())) ? item.family() : null;
    }

    /** Whether it comes in {@code shape}; null is the whole block, which every family has. */
    public boolean has(@Nullable PlateShape shape) {
        return shape == null || shapes.contains(shape);
    }

    /** What it goes in as when its holder picked {@code picked}: that, or null, the whole block, for a shape it does not come in. */
    @Nullable
    public PlateShape next(@Nullable PlateShape picked) {
        return has(picked) ? picked : null;
    }

    /** The shape {@code state}, a block of this family, has; null for the whole block. */
    @Nullable
    public PlateShape shapeOf(BlockState state) {
        return stairs != null && state.is(stairs.get()) ? PlateShape.STAIRS : ShapedBlock.shape(state);
    }

    /** The block that is {@code shape}; null is the whole one. */
    public Block blockOf(@Nullable PlateShape shape) {
        return (shape == null ? block : shape == PlateShape.STAIRS && stairs != null ? stairs : shaped).get();
    }

    /** {@code state}, of the block that is {@code shape}, turned by {@code turn}. */
    static BlockState lay(BlockState state, PlateShape shape, PlateTurn turn) {
        return shape == PlateShape.STAIRS ? state.setValue(ShapedBlock.FACING, turn.facing()).setValue(ShapedBlock.HALF, turn.half()) : ShapedBlock.lay(state, shape, turn);
    }

    /** {@code shape} as it goes in for a player who places it; stairs as any stairs do, joined to those beside them. */
    @Nullable
    public BlockState placed(BlockPlaceContext context, PlateShape shape) {
        Block as = blockOf(shape);
        return as instanceof ShapedBlock cut ? cut.placed(context, shape) : as.getStateForPlacement(context);
    }

    /** The whole block, or {@code shape} as it would stand in a picture: the default way round. */
    public BlockState state(@Nullable PlateShape shape) {
        BlockState state = blockOf(shape).defaultBlockState();
        return shape == null ? state : lay(state, shape, ShapedBlock.turn(state));
    }
}
