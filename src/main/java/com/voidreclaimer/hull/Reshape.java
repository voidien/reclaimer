package com.voidreclaimer.hull;

import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.body.MayBuild;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.motion.ClickRewind;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Gives a hull plate that is already placed another {@link PlateShape} (the owner's answer n1222b-q-pick of 2026-12-22: the same wheel
 * reshapes a placed plate). It costs nothing and gives nothing back, for every shape is one plate. Its wear stays, and picking the shape it
 * has turns it to its next way round. A slab and stairs are blocks of their own and are left alone.
 */
public final class Reshape {
    private Reshape() {}

    /** The grade or paint of a plate the wheel can reshape, whole or shaped; null for any other block. */
    @Nullable
    public static ModBlocks.HullSet plate(BlockState state) {
        for (ModBlocks.HullSet set : ModBlocks.HULL.values()) {
            if (state.is(set.block().get()) || state.is(set.shaped().get())) {
                return set;
            }
        }
        return null;
    }

    /** The shape of a plate {@link #plate} knows; null for the whole block. */
    @Nullable
    public static PlateShape shape(BlockState state) {
        return state.getBlock() instanceof ShapedPlateBlock ? state.getValue(ShapedPlateBlock.SHAPE) : null;
    }

    /**
     * What {@code old}, a plate of {@code set}, becomes as {@code shape} (null for the whole block), its wear kept. A shape turned by the same
     * rules as the old one keeps the way it lies; any other goes in as if it were placed there by a look along {@code look} at {@code hit} (0 to 1
     * within the block) on its {@code face}.
     */
    public static BlockState as(BlockState old, ModBlocks.HullSet set, @Nullable PlateShape shape, Direction face, Direction look, Vec3 hit) {
        PlateShape was = shape(old);
        if (shape == null) {
            return was == null ? old : set.block().get().defaultBlockState().setValue(BlockWearStage.STAGE, old.getValue(BlockWearStage.STAGE));
        }
        if (shape == was) {
            return ShapedPlateBlock.turned(old);
        }
        PlateTurn turn = PlateTurn.placed(shape, face, look, hit);
        if (was != null && was.way() == shape.way()) {
            turn = new PlateTurn(old.getValue(ShapedPlateBlock.FACING), PlateTurn.hasOtherHalf(shape) ? old.getValue(ShapedPlateBlock.HALF) : Half.BOTTOM);
        }
        return set.shaped().get().defaultBlockState().setValue(ShapedPlateBlock.SHAPE, shape).setValue(ShapedPlateBlock.FACING, turn.facing())
                .setValue(ShapedPlateBlock.HALF, turn.half()).setValue(BlockWearStage.STAGE, old.getValue(BlockWearStage.STAGE))
                .setValue(ShapedPlateBlock.WATERLOGGED, was != null && old.getValue(ShapedPlateBlock.WATERLOGGED));
    }

    /**
     * Reshapes the plate {@code player} says they aim at, if they hold a plate, reach it (also aboard a ship that flew on since, as a tool's click
     * does) and may build there, and nothing stands where it would grow. Returns whether it changed.
     */
    public static boolean at(ServerPlayer player, BlockHitResult aim, @Nullable PlateShape shape) {
        BlockPos pos = aim.getBlockPos();
        if (player.isSpectator() || !player.isAlive() || PlateItem.held(player) == null || !(player.level() instanceof ServerLevel level) || !level.isLoaded(pos)
                || !player.canInteractWithBlock(pos, 1.0) && !ClickRewind.reachedBefore(player, pos, 1.0) || !MayBuild.at(player, level, pos)) {
            return false;
        }
        BlockState old = level.getBlockState(pos);
        ModBlocks.HullSet set = plate(old);
        if (set == null) {
            return false;
        }
        BlockState now = as(old, set, shape, aim.getDirection(), player.getDirection(), aim.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ()));
        if (now == old) {
            return false;
        }
        if (!level.isUnobstructed(now, pos, CollisionContext.empty())) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.plate_shape.in_the_way"), true);
            return false;
        }
        level.setBlock(pos, now, Block.UPDATE_ALL);
        SoundType sound = now.getSoundType(level, pos, player);
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1f) / 2f, sound.getPitch() * 0.8f);
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, now));
        return true;
    }
}
