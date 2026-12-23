package com.voidreclaimer.hull;

import com.voidreclaimer.body.MayBuild;
import com.voidreclaimer.ship.motion.ClickRewind;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Gives a hull plate that is already placed another {@link PlateShape} (the owner's answer n1222b-q-pick of 2026-12-22: the same wheel
 * reshapes a placed plate); a wired plate, a lamp or a window too. It costs nothing and gives nothing back, for every shape is one plate. Its wear stays, and picking the shape it
 * has turns it to its next way round. The grade's stairs are one of its
 * shapes (made of a plate or more, so none is gained); a slab, half a plate, is a block of its own and is left alone.
 */
public final class Reshape {
    private Reshape() {}

    /**
     * What {@code old}, a block of {@code family}, becomes as {@code shape} (null for the whole block): its wear, water, dye and light are kept. A shape
     * turned by the same rules as the old one keeps the way it lies; any other goes in as if it were placed there by a look along {@code look} at
     * {@code hit} (0 to 1 within the block) on its {@code face}.
     */
    public static BlockState as(BlockState old, PlateFamily family, @Nullable PlateShape shape, Direction face, Direction look, Vec3 hit) {
        PlateShape was = family.shapeOf(old);
        if (shape == was) {
            return shape == null ? old : PlateFamily.lay(old, shape, ShapedBlock.turn(old).next(shape));
        }
        BlockState now = family.blockOf(shape).defaultBlockState();
        for (Property<?> property : old.getProperties()) {
            now = copied(now, old, property);
        }
        if (shape == null) {
            return now;
        }
        PlateTurn turn = PlateTurn.placed(shape, face, look, hit);
        if (was != null && was.way() == shape.way()) {
            turn = new PlateTurn(old.getValue(ShapedBlock.FACING), PlateTurn.hasOtherHalf(shape) ? old.getValue(ShapedBlock.HALF) : Half.BOTTOM);
        }
        return PlateFamily.lay(now, shape, turn);
    }

    private static <T extends Comparable<T>> BlockState copied(BlockState to, BlockState from, Property<T> property) {
        return to.trySetValue(property, from.getValue(property));
    }

    /**
     * Reshapes the plate {@code player} says they aim at, if they hold a plate, reach it (also aboard a ship that flew on since, as a tool's click
     * does) and may build there, it comes in that shape, and nothing stands where it would grow. What it holds (a wired plate's or a lamp's power)
     * stays in it. Returns whether it changed.
     */
    public static boolean at(ServerPlayer player, BlockHitResult aim, @Nullable PlateShape shape) {
        BlockPos pos = aim.getBlockPos();
        if (player.isSpectator() || !player.isAlive() || PlateItem.held(player) == null || !(player.level() instanceof ServerLevel level) || !level.isLoaded(pos)
                || !player.canInteractWithBlock(pos, 1.0) && !ClickRewind.reachedBefore(player, pos, 1.0) || !MayBuild.at(player, level, pos)) {
            return false;
        }
        BlockState old = level.getBlockState(pos);
        PlateFamily family = PlateFamily.of(old);
        if (family == null) {
            return false;
        }
        if (!family.has(shape)) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.plate_shape.not_in", family.block().get().getName()), true);
            return false;
        }
        BlockState now = as(old, family, shape, aim.getDirection(), Turns.look(player, aim), aim.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ()));
        if (shape == PlateShape.STAIRS) {
            // Joined to the stairs beside it, as a placed one is.
            now = Block.updateFromNeighbourShapes(now, level, pos);
        }
        if (now == old) {
            return false;
        }
        if (!level.isUnobstructed(now, pos, CollisionContext.empty())) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.plate_shape.in_the_way"), true);
            return false;
        }
        // The whole block and the shaped one are two blocks, so the game makes a new block entity: it takes over what the old one held.
        BlockEntity had = now.is(old.getBlock()) ? null : level.getBlockEntity(pos);
        CompoundTag held = had == null ? null : had.saveWithoutMetadata(level.registryAccess());
        Clearable.tryClear(had); // so that it drops nothing as it goes
        level.setBlock(pos, now, Block.UPDATE_ALL);
        if (held != null && level.getBlockEntity(pos) instanceof BlockEntity has) {
            has.loadWithComponents(held, level.registryAccess());
            has.setChanged();
        }
        SoundType sound = now.getSoundType(level, pos, player);
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1f) / 2f, sound.getPitch() * 0.8f);
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, now));
        return true;
    }
}
