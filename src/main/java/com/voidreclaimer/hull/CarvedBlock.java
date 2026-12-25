package com.voidreclaimer.hull;

import com.simibubi.create.api.contraption.transformable.TransformableBlock;
import com.simibubi.create.api.schematic.requirement.SpecialBlockItemRequirement;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.voidreclaimer.registry.ModDataComponents;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A block cut into pieces with the Plate Carver, and made of the pieces of other blocks ({@link Carving}, in its {@link CarvedBlockEntity}). It
 * holds as a Hull Plate does, whatever it is made of, and weighs an eighth of one for each half cube with a piece in it. What a ship and a body bump into is in its state, made of half cubes
 * ({@link Carving#halves}); what a look finds is the pieces themselves. It hides nothing behind it, so light passes. Broken, it is one item
 * that carries its pieces and can be set down again.
 */
public class CarvedBlock extends Block implements EntityBlock, IWrenchable, SpecialBlockItemRequirement, TransformableBlock {
    /** Which way its north stands: a quarter turn turns the pieces with it, wherever a state is turned (a print, a contraption). */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** {@link Carving#halves}, as they stand facing north. */
    public static final IntegerProperty HALVES = IntegerProperty.create("halves", 1, 255);
    private static final VoxelShape[] COLLISION = new VoxelShape[256 * 4];

    public CarvedBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(HALVES, 255));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALVES);
    }

    /** {@code state} for a block of these pieces, of which there is at least one. */
    public static BlockState of(BlockState state, Carving carving) {
        return state.setValue(HALVES, carving.halves());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CarvedBlockEntity(pos, state);
    }

    /** An item with no pieces is no block to place, but one with pieces it can't read is: they stay in it until they can be read. */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Carving carving = context.getItemInHand().get(ModDataComponents.CARVING.get());
        if (carving == null) {
            var kept = context.getItemInHand().get(ModDataComponents.KEPT_UNREAD.get());
            return kept != null && kept.contains(CarvedBlockEntity.SAVED) ? defaultBlockState().setValue(FACING, context.getHorizontalDirection()) : null;
        }
        return carving.count() == 0 ? null : of(defaultBlockState(), carving).setValue(FACING, context.getHorizontalDirection());
    }

    /** The half cubes a state of this block, or of a {@link DomeBlock}, is made of. */
    static VoxelShape collision(BlockState state) {
        Direction facing = state.getValue(FACING);
        int halves = state.getValue(HALVES);
        int key = halves * 4 + facing.get2DDataValue();
        VoxelShape made = COLLISION[key];
        if (made == null) {
            made = Shapes.empty();
            for (int i = 0; i < 8; i++) {
                if ((halves & 1 << i) != 0) {
                    double x = (i & 1) / 2.0;
                    double z = (i >> 1 & 1) / 2.0;
                    double y = (i >> 2) / 2.0;
                    made = Shapes.or(made, Shapes.box(x, y, z, x + 0.5, y + 0.5, z + 0.5));
                }
            }
            COLLISION[key] = made = Turns.turn(made, Turns.to(facing));
        }
        return made;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape outline = level.getBlockEntity(pos) instanceof CarvedBlockEntity carved ? carved.outline(state.getValue(FACING)) : null;
        return outline == null ? collision(state) : outline;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return collision(state);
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

    /** Tipped over or mirrored, it is its pieces that change ({@link CarvedBlockEntity#transform}), told apart by the way it faced; Create would turn that too. */
    @Override
    public BlockState transform(BlockState state, StructureTransform transform) {
        return transform.rotationAxis == Direction.Axis.Y ? rotate(state, transform.rotation) : state;
    }

    /** A wrench turns it a quarter; a sneaking one picks it up, pieces and all. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        if (CoverFrame.sneakingInFlight(context)) {
            return onSneakWrenched(state, context);
        }
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (context.getPlayer() == null || !com.voidreclaimer.body.MayBuild.at(context.getPlayer(), level, pos)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            level.setBlock(pos, rotate(state, Rotation.CLOCKWISE_90), Block.UPDATE_ALL);
            IWrenchable.playRotateSound(level, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        ItemStack stack = super.getCloneItemStack(state, target, level, pos, player);
        if (level.getBlockEntity(pos) instanceof CarvedBlockEntity carved) {
            stack.applyComponents(carved.collectComponents());
        }
        return stack;
    }

    /** Its blocks are asked for by its {@link CarvedBlockEntity}; nobody has the block itself, and with no pieces known there is nothing to put down. */
    @Override
    public ItemRequirement getRequiredItems(BlockState state, @Nullable BlockEntity blockEntity) {
        return blockEntity == null ? ItemRequirement.INVALID : ItemRequirement.NONE;
    }

    @Override
    public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        return level.getBlockEntity(pos) instanceof CarvedBlockEntity carved
                ? carved.most().map(most -> most.getSoundType(level, pos, entity)).orElseGet(() -> super.getSoundType(state, level, pos, entity))
                : super.getSoundType(state, level, pos, entity);
    }

    @Override
    public boolean hasDynamicLightEmission(BlockState state) {
        return true;
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        return KeptLight.at(level, pos);
    }
}
