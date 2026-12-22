package com.voidreclaimer.dust;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A bucket of dust poured into the world by an open Create pipe end (the owner's answer of 2026-12-21, n1221h-fluid-blocks-which: all
 * eight fluids get a world block, dust included): one still block, 10 dust of the kind its block entity keeps, drawn by the fluid renderer
 * in that kind's colour. It never spreads or falls, in deep space or on Earth (dust is a powder held where it was let out), and an open pipe
 * end facing it or a hose pulley over it drains it back with its kind ({@link DustPour}, {@link DustHose}). As water's block: no collision, no drop, anything placed replaces it. An
 * empty bucket takes it up as a {@link DustBucketItem} of its kind, which pours it again.
 */
public class DustPoolBlock extends BaseEntityBlock implements BucketPickup {
    public static final MapCodec<DustPoolBlock> CODEC = simpleCodec(DustPoolBlock::new);

    public DustPoolBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return DustFluid.SOURCE.get().defaultFluidState();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    /** Nothing to aim at or mine, as water's block: a click goes through to what is behind, and a bucket meets the fluid's own shape. */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    /**
     * A bucket of the pool's kind, the pool gone; nothing, the pool left, when it has no kind or no plain bucket in a hand takes it. A dispenser
     * and NeoForge's {@code FluidUtil} (a tank item of another mod) ask here too, and keep only the item or its fluid, not the kind.
     */
    @Override
    public ItemStack pickupBlock(@Nullable Player player, LevelAccessor level, BlockPos pos, BlockState state) {
        if (player == null || !player.isHolding(Items.BUCKET) || !(level.getBlockEntity(pos) instanceof DustPoolBlockEntity pool) || pool.kind() == null) {
            return ItemStack.EMPTY;
        }
        ItemStack bucket = DustBucketItem.of(pool.kind());
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 11);
        return bucket;
    }

    @Override
    public Optional<SoundEvent> getPickupSound() {
        return Optional.of(SoundEvents.BUCKET_FILL);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DustPoolBlockEntity(pos, state);
    }
}
