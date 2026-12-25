package com.voidreclaimer.probe;

import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import com.voidreclaimer.hull.ShapedBlock;
import com.voidreclaimer.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.items.IItemHandler;

/** A launcher for Remote Shells and Relays: a shaft through two opposite faces, with its screen on a right-click. */
public class ProbeLauncherBlock extends HorizontalKineticBlock implements IBE<ProbeLauncherBlockEntity> {
    public ProbeLauncherBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection());
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == getRotationAxis(state);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(HORIZONTAL_FACING).getAxis();
    }

    @Override
    public Class<ProbeLauncherBlockEntity> getBlockEntityClass() {
        return ProbeLauncherBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ProbeLauncherBlockEntity> getBlockEntityType() {
        return ModBlockEntities.PROBE_LAUNCHER.get();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @javax.annotation.Nullable net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer != null && !(placer instanceof net.neoforged.neoforge.common.util.FakePlayer) && level.getBlockEntity(pos) instanceof ProbeLauncherBlockEntity launcher) {
            launcher.setOwner(placer.getUUID());
        }
    }

    /** Create's wrench turns it, where any other click opens it. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return ShapedBlock.wrench(stack) ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ProbeLauncherBlockEntity launcher) {
            // One a schematic or a command placed has nobody yet, and a computer's shot from it would have nobody to go to.
            if (!launcher.hasOwner()) {
                launcher.setOwner(player.getUUID());
            }
            player.openMenu(launcher);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        if (!state.is(replacement.getBlock()) && level.getBlockEntity(pos) instanceof ProbeLauncherBlockEntity launcher) {
            if (!level.isClientSide) {
                // What it kept as saved and can read now drops with its slots; what it can't read goes with its item (the loot table, L134).
                launcher.dropKept(level);
            }
            for (IItemHandler items : java.util.List.of(launcher.payload(), launcher.casings(), launcher.coils())) {
                for (int slot = 0; slot < items.getSlots(); slot++) {
                    ItemStack stack = items.getStackInSlot(slot);
                    Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack.copy());
                }
            }
        }
        super.onRemove(state, level, pos, replacement, moved);
    }
}
