package com.voidreclaimer.hull;

import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A block of the hull that comes in shapes: the whole block, the shaped one, and the shapes it has, in the order the shape wheel shows them. One
 * item stands for both ({@link PlateItem}), so every shape costs one and gives one back.
 */
public record PlateFamily(Supplier<? extends Block> block, Supplier<? extends Block> shaped, List<PlateShape> shapes) {
    public static final PlateFamily WIRED_PLATE = new PlateFamily(ModBlocks.WIRED_HULL_PLATE, ModBlocks.WIRED_HULL_PLATE_SHAPED, List.of(PlateShape.values()));
    public static final PlateFamily LAMP = new PlateFamily(ModBlocks.HULL_LAMP, ModBlocks.HULL_LAMP_SHAPED, PlateShape.SLOPING);
    public static final PlateFamily VIEWPORT = new PlateFamily(ModBlocks.VIEWPORT, ModBlocks.VIEWPORT_SHAPED, PlateShape.SLOPING);

    /** A grade or paint of plain plate, in every shape. */
    public static PlateFamily of(ModBlocks.HullSet set) {
        return new PlateFamily(set.block(), set.shaped(), List.of(PlateShape.values()));
    }

    /** A grade of Cover Frame, in every shape. */
    public static PlateFamily of(ModBlocks.FrameSet set) {
        return new PlateFamily(set.block(), set.shaped(), List.of(PlateShape.values()));
    }

    /** The family {@code state} is of, whole or shaped, by the item that stands for it; null for any other block. */
    @Nullable
    public static PlateFamily of(BlockState state) {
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

    /** The whole block, or {@code shape} as it would stand in a picture: the default way round. */
    public BlockState state(@Nullable PlateShape shape) {
        return shape == null ? block.get().defaultBlockState() : ShapedBlock.lay(shaped.get().defaultBlockState(), shape, ShapedBlock.turn(shaped.get().defaultBlockState()));
    }
}
