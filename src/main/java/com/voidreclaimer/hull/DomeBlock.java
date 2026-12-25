package com.voidreclaimer.hull;

import com.simibubi.create.api.contraption.transformable.TransformableBlock;
import com.simibubi.create.api.schematic.requirement.SpecialBlockItemRequirement;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One block of a glass dome (windows-domes, 2026-12-25), put up with the {@link DomeBuilderItem}: which one is in its {@link DomeBlockEntity}. What a
 * ship bumps into is in its state, as a {@link CarvedBlock}'s is; a body comes closer ({@link #getCollisionShape}). It has no item: it is Viewports, and drops what it took. Each stands by itself, so
 * with one gone the dome has a hole and is whole again when the builder fills it.
 */
public class DomeBlock extends Block implements EntityBlock, SpecialBlockItemRequirement, TransformableBlock {
    /** Which way its north stands: a quarter turn turns the whole dome, wherever a state is turned (a print, a contraption). */
    public static final DirectionProperty FACING = CarvedBlock.FACING;
    public static final IntegerProperty HALVES = CarvedBlock.HALVES;

    public DomeBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(HALVES, 255));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALVES);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DomeBlockEntity(pos, state);
    }

    /** The piece at {@code pos} as it stands in the world; null for anything else. */
    @Nullable
    public static DomePiece at(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof DomeBlockEntity dome ? dome.standing() : null;
    }

    /** A dye tints the whole dome, all of it that stands: one dye, whatever its size. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return Dome.dye(stack, level, pos, player);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return CarvedBlock.collision(state);
    }

    /**
     * Half as coarse as the half cubes of its state, from the piece it is. Sable makes one shape for each state and asks for it at {@link BlockPos#ZERO}:
     * there the state answers, as it does while the piece is not known.
     */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = pos.equals(BlockPos.ZERO) || !(level.getBlockEntity(pos) instanceof DomeBlockEntity dome) ? null : dome.shape();
        return shape == null ? CarvedBlock.collision(state) : shape;
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return CarvedBlock.collision(state);
    }

    /** As many of what the loot table gives as it took Viewports: some blocks took none. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        DomePiece piece = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof DomeBlockEntity dome ? dome.standing() : null;
        if (piece == null) {
            return drops;
        }
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < piece.cell().glass(); i++) {
            drops.forEach(each -> out.add(each.copy()));
        }
        return out;
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1f;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    /** Tipped over or mirrored, it is its place in the dome that changes ({@link DomeBlockEntity#transform}). */
    @Override
    public BlockState transform(BlockState state, StructureTransform transform) {
        return transform.rotationAxis == Direction.Axis.Y ? rotate(state, transform.rotation) : state;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return new ItemStack(ModBlocks.VIEWPORT.get());
    }

    /** Its Viewports are asked for by its {@link DomeBlockEntity}; with no dome known there is nothing to put down. */
    @Override
    public ItemRequirement getRequiredItems(BlockState state, @Nullable BlockEntity blockEntity) {
        return blockEntity == null ? ItemRequirement.INVALID : ItemRequirement.NONE;
    }
}
