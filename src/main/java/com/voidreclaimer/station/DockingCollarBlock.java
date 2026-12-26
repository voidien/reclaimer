package com.voidreclaimer.station;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import com.voidreclaimer.hull.tube.TubeBlock;
import com.voidreclaimer.hull.tube.TubeKind;
import com.voidreclaimer.hull.tube.TubePart;
import com.voidreclaimer.registry.ModBlockEntities;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Docking Collar: a Docking Clamp in the shape of a ring, eight blocks round a way through one block wide, that goes on the end of a narrow
 * station tube. One of the eight, the one with the brass box, does its work ({@link DockingCollarBlockEntity}); a click or a signal at any of them is
 * one at that. The box also makes the ring look different every way it is turned, so that block stays the same one however its ship is laid down.
 */
public class DockingCollarBlock extends TubeBlock implements EntityBlock, IProxyHoveringInformation {
    private static final TubePart PART = new TubePart(TubeKind.COLLAR, 3);
    /** The place in the ring of the block with the block entity. */
    public static final int MAIN = PART.cells().indexOf(TubePart.BOX);

    public DockingCollarBlock(Properties properties) {
        super(properties);
        registerDefaultState(state(0, MAIN));
    }

    @Override
    public TubePart part() {
        return PART;
    }

    @Override
    protected MapCodec<? extends TubeBlock> codec() {
        return simpleCodec(DockingCollarBlock::new);
    }

    /** The way it faces, out of its tube. */
    public Direction facing(BlockState state) {
        return way(state).turn(Direction.EAST);
    }

    /** Its eight blocks, whether they are there or not. */
    public List<BlockPos> ring(BlockPos pos, BlockState state) {
        BlockPos start = start(pos, state);
        return PART.cells().stream().map(cell -> start.offset(way(state).turn(cell))).toList();
    }

    /** The block of the ring at {@code pos} that has the block entity. */
    public BlockPos main(BlockPos pos, BlockState state) {
        return start(pos, state).offset(way(state).turn(PART.cells().get(MAIN)));
    }

    /** Whether all eight blocks of the ring at {@code pos} are there. */
    public boolean isWhole(LevelReader level, BlockPos pos, BlockState state) {
        List<BlockPos> ring = ring(pos, state);
        for (int spot = 0; spot < ring.size(); spot++) {
            if (level.getBlockState(ring.get(spot)) != state(turn(state), spot)) {
                return false;
            }
        }
        return true;
    }

    /** The collar the block at {@code pos} is of; null when its main block is gone. */
    @Nullable
    public static DockingCollarBlockEntity at(LevelReader level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof DockingCollarBlock collar && level.getBlockEntity(collar.main(pos, state)) instanceof DockingCollarBlockEntity entity
                && entity.getBlockState() == collar.state(collar.turn(state), MAIN) ? entity : null;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return spot(state) == MAIN ? new DockingCollarBlockEntity(pos, state) : null;
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() || type != ModBlockEntities.DOCKING_COLLAR.get() ? null
                : (BlockEntityTicker<T>) (BlockEntityTicker<DockingCollarBlockEntity>) DockingClampBlockEntity::serverTick;
    }

    /** As a clamp that goes does, its main block lets go of the ship it holds. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        DockingClampBlock.letGoAsItGoes(state, level, pos, newState, movedByPiston);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** A wrench turns round which way fluid and power go between the vessel it holds and its pipes and cables; sneaking, it does nothing here. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return at(level, pos) instanceof DockHolder holder && DockFill.wrenched(held, holder, level, pos, player) ? ItemInteractionResult.sidedSuccess(level.isClientSide())
                : super.useItemOn(held, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        DockingCollarBlockEntity collar = at(level, pos);
        return collar == null ? InteractionResult.PASS : DockingClampBlock.use(collar, level, player);
    }

    /** Goggles read the whole ring anywhere on it. */
    @Override
    public BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
        return main(pos, state);
    }
}
