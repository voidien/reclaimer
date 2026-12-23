package com.voidreclaimer.hull;

import com.voidreclaimer.blockwear.WearingBlock;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A whole {@link CoverFrame}. A wrench turns its cover: a log the other way, a furnace-like face to the next side. */
public class CoverFrameBlock extends WearingBlock implements CoverFrame {
    public CoverFrameBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(SEE_THROUGH, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SEE_THROUGH);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return CoverFrame.use(stack, state, level, pos, player, hand, hit);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        if (CoverFrame.sneakingInFlight(context)) {
            return onSneakWrenched(state, context);
        }
        Level level = context.getLevel();
        if (!(level.getBlockEntity(context.getClickedPos()) instanceof CoverFrameBlockEntity frame) || frame.cover() == null) {
            return InteractionResult.PASS;
        }
        BlockState turned = CoverFrame.turnedCover(frame.cover());
        if (turned == frame.cover()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            frame.turn(turned);
            com.simibubi.create.content.equipment.wrench.IWrenchable.playRotateSound(level, context.getClickedPos());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        CoverFrame.removed(state, level, pos, now);
        super.onRemove(state, level, pos, now, moving);
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(SEE_THROUGH) ? Shapes.empty() : super.getOcclusionShape(state, level, pos);
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(SEE_THROUGH) ? Shapes.empty() : super.getVisualShape(state, level, pos, context);
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(SEE_THROUGH) ? 1f : super.getShadeBrightness(state, level, pos);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(SEE_THROUGH) || super.propagatesSkylightDown(state, level, pos);
    }

    @Override
    public boolean hidesNeighborFace(BlockGetter level, BlockPos pos, BlockState state, BlockState beside, Direction side) {
        return state.getValue(SEE_THROUGH) && CoverFrame.hides(level, pos, beside, side);
    }

    @Override
    public boolean supportsExternalFaceHiding(BlockState state) {
        return true;
    }

    @Override
    public BlockState getAppearance(BlockState state, BlockAndTintGetter level, BlockPos pos, Direction side, @Nullable BlockState asks, @Nullable BlockPos from) {
        BlockState cover = CoverFrame.coverAt(level, pos);
        return cover == null ? state : cover;
    }

    @Override
    public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        return CoverFrame.sound(state, level, pos, entity, super.getSoundType(state, level, pos, entity));
    }

    @Override
    public boolean hasDynamicLightEmission(BlockState state) {
        return true;
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        return CoverFrame.light(level, pos);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        CoverFrame.hint(lines);
    }
}
