package com.voidreclaimer.machine;

import com.voidreclaimer.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One block of a Folded Solar Wing that is out: solid, drawn by its root, and gone as soon as its root is, or is folded. Broken, it folds the wing.
 */
public class SolarWingSheetBlock extends Block {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** How many blocks from its root it is. */
    public static final IntegerProperty OUT = IntegerProperty.create("out", 1, SolarWingRules.LENGTH);
    private static final VoxelShape SHAPE = box(0, 6, 0, 16, 10, 16);

    public SolarWingSheetBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OUT, 1));
    }

    BlockState sheet(Direction way, int out) {
        return defaultBlockState().setValue(FACING, way).setValue(OUT, out);
    }

    /** Where the root of the sheet at {@code pos} is. */
    public static BlockPos root(BlockPos pos, BlockState state) {
        return pos.relative(state.getValue(FACING), -state.getValue(OUT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OUT);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    /** Whether the root is there and out. */
    private static boolean held(LevelReader level, BlockPos pos, BlockState state) {
        BlockPos at = root(pos, state);
        if (!level.isAreaLoaded(at, 0)) {
            return true;
        }
        BlockState root = level.getBlockState(at);
        return root.getBlock() instanceof SolarWingBlock && root.getValue(SolarWingBlock.OPEN) && root.getValue(SolarWingBlock.FACING) == state.getValue(FACING);
    }

    /** Looks a tick later: a ship being put together moves its blocks one after another. */
    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState there, LevelAccessor level, BlockPos pos, BlockPos next) {
        if (!held(level, pos, state)) {
            level.scheduleTick(pos, this, 1);
        }
        return state;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!held(level, pos, state)) {
            level.removeBlock(pos, false);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos root = root(pos, state);
        BlockState wing = level.getBlockState(root);
        return wing.getBlock() instanceof SolarWingBlock ? wing.useWithoutItem(level, player, hit.withPosition(root)) : InteractionResult.PASS;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockState now = super.playerWillDestroy(level, pos, state, player);
        if (!level.isClientSide() && level.getBlockEntity(root(pos, state)) instanceof SolarWingBlockEntity wing) {
            wing.set(false);
        }
        return now;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(ModItems.SOLAR_WING.get());
    }
}
