package com.voidreclaimer.machine;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * A kinetic machine block with a shaft through two opposite faces (the {@code axis} property, set when placed). The
 * machine itself lives in the block entity; stress impact is registered in {@link MachineSetup}.
 */
public class MachineBlock<T extends KineticBlockEntity> extends RotatedPillarKineticBlock implements IBE<T> {
    private final Class<T> entityClass;
    private final Supplier<BlockEntityType<? extends T>> entityType;

    public MachineBlock(Properties properties, Class<T> entityClass, Supplier<BlockEntityType<? extends T>> entityType) {
        super(properties);
        this.entityClass = entityClass;
        this.entityType = entityType;
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == state.getValue(AXIS);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(AXIS);
    }

    /** A machine that holds items ({@link HoldsItems}) drops them when it is broken, as the Payload Chamber does. */
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof HoldsItems machine) {
            // What it kept as saved and can read now drops with its slots; what it can't read goes with its item (the loot table, L134).
            machine.dropKeptAsItBreaks(level);
            for (int slot = 0; slot < machine.inventory().getSlots(); slot++) {
                ItemStack stack = machine.inventory().getStackInSlot(slot);
                if (!stack.isEmpty()) {
                    level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack.copy()));
                }
            }
            machine.emptySlots();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /**
     * A machine fed by hand ({@link HandFed}) takes from a hand what it would take from a hopper. Anything it has no slot for
     * falls through, so a wrench still turns the block.
     */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        BlockEntity entity = level.getBlockEntity(pos);
        if (!(entity instanceof HandFed machine) || ItemHandlerHelper.insertItem(machine.items(), stack, true).getCount() == stack.getCount()) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!level.isClientSide) {
            ItemStack left = ItemHandlerHelper.insertItem(machine.items(), stack.copy(), false);
            if (!player.getAbilities().instabuild) {
                stack.setCount(left.getCount());
            }
            entity.setChanged();
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.2f, 0.8f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** An empty main hand takes what a hand-fed machine has made: the first stack into that hand, any others into the inventory. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockEntity entity = level.getBlockEntity(pos);
        if (!(entity instanceof HandFed machine) || !player.getMainHandItem().isEmpty()) {
            return super.useWithoutItem(state, level, pos, player, hit);
        }
        IItemHandler items = machine.items();
        boolean took = false;
        for (int slot = 0; slot < items.getSlots(); slot++) {
            ItemStack out = items.extractItem(slot, Integer.MAX_VALUE, level.isClientSide);
            if (out.isEmpty()) {
                continue;
            }
            took = true;
            if (level.isClientSide) {
                continue;
            }
            if (player.getMainHandItem().isEmpty()) {
                player.setItemInHand(InteractionHand.MAIN_HAND, out);
            } else {
                player.getInventory().placeItemBackInInventory(out);
            }
        }
        if (!took) {
            return super.useWithoutItem(state, level, pos, player, hit);
        }
        if (!level.isClientSide) {
            entity.setChanged();
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.2f, 1.2f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public Class<T> getBlockEntityClass() {
        return entityClass;
    }

    @Override
    public BlockEntityType<? extends T> getBlockEntityType() {
        return entityType.get();
    }
}
