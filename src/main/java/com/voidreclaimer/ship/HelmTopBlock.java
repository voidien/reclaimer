package com.voidreclaimer.ship;

import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The upper half of the Helm's chair, which rises into the block above. A look only reaches the blocks it passes through, so however tall
 * the Helm's own shape, this is what makes the back of the chair answer a click. There is nothing to hit: bodies pass through it, and any
 * other block can take its place. A Helm grows one wherever it has room ({@link HelmBlock#growTop}), so a chair from an old save gets one.
 */
public class HelmTopBlock extends Block {
    /** The top of the chair and the Helm below it, so a look at either outlines the whole chair. */
    private static final VoxelShape SHAPE = Block.box(0, -16, 0, 16, 14.5, 16);

    public HelmTopBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return HelmBlock.forLook(SHAPE, context);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos helm = pos.below();
        return level.getBlockState(helm).is(ModBlocks.HELM.get()) ? level.getBlockState(helm).useWithoutItem(level, player, hit.withPosition(helm))
                : InteractionResult.PASS;
    }

    /** Mining the chair anywhere mines the chair. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel && level.getBlockState(pos.below()).is(ModBlocks.HELM.get())) {
            level.destroyBlock(pos.below(), !player.getAbilities().instabuild, player);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN && !neighbor.is(ModBlocks.HELM.get()) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }
}
