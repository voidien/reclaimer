package com.voidreclaimer.hull;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.voidreclaimer.body.MayBuild;
import com.voidreclaimer.registry.ModTags;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A Cover Frame, whole ({@link CoverFrameBlock}) or in a shape ({@link ShapedCoverFrameBlock}): a hull block that takes the look of another full
 * block (the owner's answers of 2026-12-22, n1222b-q-covers). It takes one of that block and gives it back. The frame alone decides weight and
 * strength: a cover is a look, with its sound and its light. What it wears is in its {@link CoverFrameBlockEntity}; only whether that is
 * see-through is in its state, for the game asks a state alone what light and faces it hides.
 */
public interface CoverFrame extends IWrenchable, net.minecraft.world.level.block.EntityBlock {
    /** Its cover lets light and looks through (glass, leaves), so it hides nothing behind it. */
    BooleanProperty SEE_THROUGH = BooleanProperty.create("see_through");

    /** The block the frame at {@code pos} looks like; null for a bare one, for any other block, and where nothing is loaded. */
    @Nullable
    static BlockState coverAt(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof CoverFrameBlockEntity frame ? frame.cover() : null;
    }

    /**
     * What {@code player}'s click with {@code stack} would cover the frame with, as the block would be placed by that click; null for what
     * is no cover: any but a whole, solid block with a plain model, a machine (it holds things or opens a screen), another frame, or one in
     * {@link ModTags#COVER_FRAME_REFUSED}. {@link ModTags#COVER_FRAME_ALLOWED} lets one in that keeps something, as a Hull Lamp keeps its power.
     */
    @Nullable
    static BlockState coverOf(Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (!(stack.getItem() instanceof BlockItem item) || Carving.Material.wearsAnother(item.getBlock().defaultBlockState()) || item.getBlock().defaultBlockState().is(ModTags.COVER_FRAME_REFUSED)) {
            return null;
        }
        BlockState placed = item.getBlock().getStateForPlacement(new BlockPlaceContext(player, hand, stack, hit));
        BlockState state = unlit(placed == null ? item.getBlock().defaultBlockState() : placed);
        boolean allowed = state.is(ModTags.COVER_FRAME_ALLOWED);
        boolean plain = state.getRenderShape() == RenderShape.MODEL && state.isCollisionShapeFullBlock(level, pos);
        return plain && (allowed || !state.hasBlockEntity() && state.getMenuProvider(level, pos) == null) ? state : null;
    }

    /** A lamp put in beside a powered block comes lit, and nothing would ever put it out: it is taken as it is made. */
    private static BlockState unlit(BlockState state) {
        return state.hasProperty(BlockStateProperties.LIT) ? state.setValue(BlockStateProperties.LIT, state.getBlock().defaultBlockState().getValue(BlockStateProperties.LIT)) : state;
    }

    /** A bare frame takes one block from the hand; a covered one, or a hand that holds no cover, is as any block to click. */
    static ItemInteractionResult use(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof CoverFrameBlockEntity frame) || frame.cover() != null || !MayBuild.at(player, level, pos)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        BlockState cover = coverOf(level, pos, player, hand, stack, hit);
        if (cover == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            frame.cover(cover, stack.copyWithCount(1));
            stack.consume(1, player);
            sound(level, pos, cover.getSoundType(level, pos, player), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void sound(Level level, BlockPos pos, SoundType sound, boolean on) {
        level.playSound(null, pos, on ? sound.getPlaceSound() : sound.getBreakSound(), net.minecraft.sounds.SoundSource.BLOCKS, (sound.getVolume() + 1f) / 2f, sound.getPitch() * 0.8f);
    }

    /** With a sneaking wrench the cover comes off first, back to the hand it came from; a bare frame is picked up as any wrenched block. */
    @Override
    default InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (!(level.getBlockEntity(pos) instanceof CoverFrameBlockEntity frame) || frame.cover() == null) {
            return IWrenchable.super.onSneakWrenched(state, context);
        }
        if (player == null || !MayBuild.at(player, level, pos)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            SoundType sound = frame.cover().getSoundType(level, pos, player);
            ItemStack back = frame.uncover();
            if (!player.hasInfiniteMaterials()) {
                player.getInventory().placeItemBackInInventory(back);
            }
            sound(level, pos, sound, false);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * Whether a wrench that comes as a plain one is a flying body's sneaking one. Shift is the down thruster in flight and the game's own
     * sneak is off, so Create asks {@code onWrenched}; without this no cover came off and no carved block was picked up while flying.
     */
    static boolean sneakingInFlight(UseOnContext context) {
        return context.getPlayer() != null && com.voidreclaimer.flight.FlightSneakUse.sneaking(context.getPlayer());
    }

    /** Whether a wrench takes something off a block for a flying body however fast it goes: those that ask {@link #sneakingInFlight}, and trim; and a painted plate, which it only turns the painting of. */
    public static boolean answersInFlight(BlockState state) {
        return state.getBlock() instanceof CoverFrame || state.getBlock() instanceof CarvedBlock || state.getBlock() instanceof TrimBlock
                || state.getBlock() instanceof StenciledPlateBlock;
    }

    /** The cover's next way round: a log's axis, or the way it faces; the same state for one with a single way. */
    static BlockState turnedCover(BlockState cover) {
        for (var property : java.util.List.of(BlockStateProperties.AXIS, BlockStateProperties.FACING, BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.HORIZONTAL_AXIS)) {
            if (cover.hasProperty(property)) {
                return cover.cycle(property);
            }
        }
        return cover;
    }

    /**
     * What a frame does as another block stands in its place, a frame in another shape too (a schematicannon's): its cover drops. {@link Reshape},
     * which hands the cover over, empties the old frame first.
     */
    static void removed(BlockState state, Level level, BlockPos pos, BlockState now) {
        if (!state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof CoverFrameBlockEntity frame) {
            frame.dropCover();
        }
    }

    /** What light it gives: its cover's, kept by the chunk, where the light engine can read it from any thread. */
    static int light(BlockGetter level, BlockPos pos) {
        return KeptLight.at(level, pos);
    }

    static SoundType sound(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos, @Nullable net.minecraft.world.entity.Entity entity, SoundType bare) {
        BlockState cover = coverAt(level, pos);
        return cover == null ? bare : cover.getSoundType(level, pos, entity);
    }

    /** Whether the frame at {@code pos}, see-through as {@code beside} is, hides the side of {@code beside} it touches: two panes of glass are drawn as one. */
    static boolean hides(BlockGetter level, BlockPos pos, BlockState beside, Direction side) {
        BlockState cover = coverAt(level, pos);
        if (cover == null) {
            return false;
        }
        BlockState seen = beside.getBlock() instanceof CoverFrame ? coverAt(level, pos.relative(side)) : beside;
        return seen != null && seen.skipRendering(cover, side.getOpposite());
    }

    static void hint(java.util.List<Component> lines) {
        lines.add(Component.translatable("tooltip.void_reclaimer.cover_frame").withStyle(net.minecraft.ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.void_reclaimer.cover_frame.off").withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    static void sync(Level level, BlockPos pos, BlockState state) {
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_ALL);
    }

    @Override
    default BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CoverFrameBlockEntity(pos, state);
    }
}
