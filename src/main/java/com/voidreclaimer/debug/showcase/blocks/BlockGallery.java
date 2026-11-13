package com.voidreclaimer.debug.showcase.blocks;

import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.hull.IrisHatchBlock;
import com.voidreclaimer.hull.SlidingHatchBlock;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * One gallery of the blocks hall: every block of ours that {@link BlockCategories} puts in it, read from the block registry as it is built,
 * so a new block shows up without anyone touching the hall. Each stands on a pale plate, the way it is placed: stairs turned to show their
 * steps, a pillar along each axis, a door placed as a player would, a hatch as a small door of four, a pane two wide so it joins. A block
 * that would change the world when placed is shown in a glow item frame instead, and its name says so.
 */
final class BlockGallery implements Exhibit {
    private static final List<BlockPos> TWO_BY_TWO = List.of(BlockPos.ZERO, new BlockPos(1, 0, 0), new BlockPos(0, 1, 0), new BlockPos(1, 1, 0));

    private final String id;
    private final int slot;
    private final BlockCategories.Gallery gallery;
    private final List<String> label;
    private final Function<ServerLevel, List<ItemStack>> supplies;

    BlockGallery(String id, int slot, BlockCategories.Gallery gallery, List<String> label, Function<ServerLevel, List<ItemStack>> supplies) {
        this.id = id;
        this.slot = slot;
        this.gallery = gallery;
        this.label = List.copyOf(label);
        this.supplies = supplies;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public Wing wing() {
        return Wing.BLOCKS;
    }

    @Override
    public int slot() {
        return slot;
    }

    @Override
    public boolean needsEntities() {
        return pedestals().pieces().stream().anyMatch(piece -> piece.kind() == Pedestals.Kind.FRAME);
    }

    @Override
    public Footprint bounds() {
        return Pedestals.footprint(pedestals().pieces().size());
    }

    @Override
    public List<String> label() {
        return label;
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return supplies.apply(level);
    }

    @Override
    public void plan(Site site, Plan plan) {
        pedestals().plan(site, plan);
    }

    @Override
    public List<String> check(Site site) {
        Pedestals pedestals = pedestals();
        List<String> problems = new ArrayList<>(pedestals.check(site));
        if (pedestals.pieces().isEmpty()) {
            problems.add("the " + gallery + " gallery has nothing to show");
        }
        return problems;
    }

    @Override
    public Optional<String> what(Site site, BlockPos at) {
        return pedestals().what(site, at);
    }

    /** Its blocks, in the order they were registered, which keeps each hull grade's block, slab and stairs together. */
    List<Block> blocks() {
        List<Block> blocks = new ArrayList<>();
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            Block block = entry.get();
            if (block.asItem() != Items.AIR && BlockCategories.of(entry.getId().getPath()) == gallery) {
                blocks.add(block);
            }
        }
        return blocks;
    }

    private Pedestals pedestals() {
        List<Pedestals.Piece> pieces = new ArrayList<>();
        for (Block block : blocks()) {
            pieces.addAll(pieces(block));
        }
        return new Pedestals(pieces, 3);
    }

    /** How {@code block} is shown: most as one block, some as a few. */
    static List<Pedestals.Piece> pieces(Block block) {
        String path = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath();
        String name = new ItemStack(block).getHoverName().getString();
        BlockState state = block.defaultBlockState();
        if (BlockCategories.framed(path)) {
            return List.of(new Pedestals.Piece(name + " (in a frame: placed, it registers itself)", Pedestals.Kind.FRAME, state, List.of(BlockPos.ZERO), null));
        }
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            return List.of(new Pedestals.Piece(name, Pedestals.Kind.USE, state, List.of(BlockPos.ZERO, BlockPos.ZERO.above()), null));
        }
        if (block instanceof RotatedPillarBlock) {
            List<Pedestals.Piece> pieces = new ArrayList<>();
            for (Direction.Axis axis : Direction.Axis.values()) {
                pieces.add(Pedestals.Piece.block(name + ", along " + axis.getName(), state.setValue(RotatedPillarBlock.AXIS, axis)));
            }
            return pieces;
        }
        if (block instanceof StairBlock) {
            // Turned away from the visitor, so its steps face them.
            return List.of(Pedestals.Piece.block(name, state.setValue(StairBlock.FACING, Direction.SOUTH)));
        }
        if (block instanceof SlidingHatchBlock || block instanceof IrisHatchBlock) {
            BlockState across = state.setValue(BlockStateProperties.AXIS, Direction.Axis.Z);
            if (block instanceof SlidingHatchBlock) {
                across = across.setValue(SlidingHatchBlock.SLIDE, Direction.EAST);
            }
            return List.of(new Pedestals.Piece(name + ", a door of four", Pedestals.Kind.BLOCK, across, TWO_BY_TWO, null));
        }
        if (block instanceof IronBarsBlock) {
            return List.of(new Pedestals.Piece(name + ", two joined", Pedestals.Kind.BLOCK, state, List.of(BlockPos.ZERO, new BlockPos(1, 0, 0)), null));
        }
        return List.of(Pedestals.Piece.block(name, state));
    }
}
