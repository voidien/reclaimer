package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A stool to sit on, aboard a ship under way too: one of Create's seats with a shape of its own, so whoever sits here is carried, kept through a
 * crash and set down again as on any seat ({@code ship/SeatBack}). It has no controls: those are the Helm's and the Crew Station's.
 */
public class StoolBlock extends SeatBlock implements IWrenchable {
    public static final MapCodec<StoolBlock> CODEC = simpleCodec(StoolBlock::new);
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 8, 13);

    public StoolBlock(Properties properties) {
        super(properties, DyeColor.BROWN);
    }

    @Override
    protected MapCodec<? extends StoolBlock> codec() {
        return CODEC;
    }

    /** Sits down whatever is in hand. Create's own would turn into one of its seats at a dye. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return super.useItemOn(ItemStack.EMPTY, state, level, pos, player, hand, hit);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
