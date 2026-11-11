package com.voidreclaimer.asteroid;

import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.GravityFields;
import com.voidreclaimer.space.GravityMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A Dense Core's own field: a small sphere that pulls to the block from every side, always on, for no power
 * ({@code gravity.denseCoreRadius}, {@code gravity.denseCoreStrength}). It keeps nothing: the block entity is only there so the level
 * knows where its Dense Cores are, on both sides ({@link GravityFields}).
 */
public class DenseCoreBlockEntity extends BlockEntity implements GravityFields.Source {
    public DenseCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DENSE_CORE.get(), pos, state);
    }

    @Override
    public GravityFields.Made made() {
        double radius = Config.DENSE_CORE_RADIUS.get();
        double strength = GravityField.pullOnly(Config.DENSE_CORE_STRENGTH.get());
        return radius <= 0.0 || strength <= 0.0 ? null : new GravityFields.Made(GravityMode.POINT, Direction.UP, radius, strength, null);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        GravityFields.add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        GravityFields.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        GravityFields.remove(this);
    }
}
