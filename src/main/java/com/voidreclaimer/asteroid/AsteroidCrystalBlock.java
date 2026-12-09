package com.voidreclaimer.asteroid;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A glowing crystal cluster grown on asteroid rock ({@link AsteroidCrystals}). It is asteroid rock of its kind in every way a tag decides
 * (a drill grinds it, a tug takes it with its rock), and grinds to {@link #dustYield()} times a rock block's dust.
 */
public class AsteroidCrystalBlock extends AsteroidBlock {
    /** A cluster in the middle of its cell, smaller than a block. */
    private static final VoxelShape SHAPE = Block.box(3, 3, 3, 13, 13, 13);
    /** How many rock blocks' dust a cluster grinds to (placeholder, row n1208k-crystal-numbers). */
    public static final float DUST_YIELD = 2f;

    public AsteroidCrystalBlock(ResourceLocation dustKind, Properties properties) {
        super(dustKind, properties);
    }

    @Override
    public float dustYield() {
        return DUST_YIELD;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
