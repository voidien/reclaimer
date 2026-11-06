package com.voidreclaimer.machine;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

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
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof HoldsItems machine) {
            for (int slot = 0; slot < machine.inventory().getSlots(); slot++) {
                ItemStack stack = machine.inventory().getStackInSlot(slot);
                if (!stack.isEmpty()) {
                    level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack.copy()));
                }
            }
            machine.clearContent();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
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
