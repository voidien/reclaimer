package com.voidreclaimer.hull;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * Iris Hatch doors (the owner's answers of 2026-11-04): touching segments across the same axis are one iris, from 1 x 1 up to
 * {@link DoorGroups#MOST} blocks (16 x 16), that opens from the middle out ({@link IrisShape}) until it clears the whole square, so a
 * shuttle fits. It moves as one, partway and at a speed a computer sets, and stays fully open while any segment has a redstone signal.
 */
public final class IrisHatches {
    private IrisHatches() {}

    /** A block's place across the iris's plane. */
    public static int across(BlockPos pos, Direction.Axis axis) {
        return axis == Direction.Axis.X ? pos.getZ() : pos.getX();
    }

    /** A block's place up the iris's plane. */
    public static int up(BlockPos pos, Direction.Axis axis) {
        return axis == Direction.Axis.Y ? pos.getZ() : pos.getY();
    }

    /** {@code pos} moved {@code across} and {@code up} in the plane across {@code axis}. */
    public static BlockPos offset(BlockPos pos, Direction.Axis axis, int across, int up) {
        return switch (axis) {
            case X -> pos.offset(0, up, across);
            case Y -> pos.offset(across, 0, up);
            case Z -> pos.offset(across, up, 0);
        };
    }

    /** The segments of the iris that {@code pos} is part of, it first; empty if it is none. */
    public static List<BlockPos> door(Level level, BlockPos pos) {
        BlockState start = level.getBlockState(pos);
        if (!(start.getBlock() instanceof IrisHatchBlock)) {
            return List.of();
        }
        Direction.Axis axis = start.getValue(IrisHatchBlock.AXIS);
        return DoorGroups.flood(pos.immutable(), at -> {
            List<BlockPos> joined = new ArrayList<>(4);
            for (Direction direction : Direction.values()) {
                BlockPos next = at.relative(direction);
                if (direction.getAxis() != axis && level.isLoaded(next)) {
                    BlockState state = level.getBlockState(next);
                    if (state.getBlock() instanceof IrisHatchBlock && state.getValue(IrisHatchBlock.AXIS) == axis) {
                        joined.add(next);
                    }
                }
            }
            return joined;
        }, DoorGroups.MOST);
    }

    public static boolean powered(Level level, BlockPos pos) {
        return door(level, pos).stream().anyMatch(at -> level.getBlockState(at).getValue(IrisHatchBlock.POWERED));
    }

    public static float target(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof IrisHatchBlockEntity iris ? iris.target() : 0f;
    }

    public static boolean isMoving(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof IrisHatchBlockEntity iris && iris.isMoving(level.getGameTime());
    }

    public static float speed(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof IrisHatchBlockEntity iris ? iris.speed() : 1f;
    }

    public static boolean setOpen(Level level, BlockPos pos, boolean open, @Nullable Player player) {
        return setOpenness(level, pos, open ? 1f : 0f, player);
    }

    /** Sends the whole iris toward {@code openness}, 0 shut to 1 open, with one sound. Returns whether it moved. */
    public static boolean setOpenness(Level level, BlockPos pos, float openness, @Nullable Player player) {
        float target = DoorGroups.openness(openness);
        List<BlockPos> door = door(level, pos);
        if (door.isEmpty() || target(level, pos) == target) {
            return false;
        }
        float from = target(level, pos);
        boolean opening = target > from;
        apply(level, door, target);
        level.playSound(player, pos, opening ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.6f,
                1.1f + level.getRandom().nextFloat() * 0.1f);
        level.gameEvent(player, opening ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, pos);
        HullDoors.tellMoved(level, door, from, target);
        return true;
    }

    public static void setSpeed(Level level, BlockPos pos, double speed) {
        float kept = DoorGroups.speed(speed);
        for (BlockPos at : door(level, pos)) {
            if (level.getBlockEntity(at) instanceof IrisHatchBlockEntity iris) {
                iris.setSpeed(kept);
            }
        }
    }

    /** Each segment's collision, its place in the square and the motion; the segment lowest across, then up, draws it. */
    private static void apply(Level level, List<BlockPos> door, float target) {
        Direction.Axis axis = level.getBlockState(door.get(0)).getValue(IrisHatchBlock.AXIS);
        int minA = door.stream().mapToInt(at -> across(at, axis)).min().orElse(0);
        int minU = door.stream().mapToInt(at -> up(at, axis)).min().orElse(0);
        int width = DoorGroups.extent(door.stream().map(at -> across(at, axis)).toList());
        int height = DoorGroups.extent(door.stream().map(at -> up(at, axis)).toList());
        BlockPos drawer = door.stream().min(java.util.Comparator.<BlockPos>comparingInt(at -> up(at, axis)).thenComparingInt(at -> across(at, axis))).orElse(door.get(0));
        float speed = speed(level, door.get(0));
        long now = level.getGameTime();
        for (BlockPos at : door) {
            int i = across(at, axis) - minA;
            int j = up(at, axis) - minU;
            BlockState state = level.getBlockState(at);
            boolean clear = IrisShape.clear(i, j, width, height, target);
            if (state.getValue(IrisHatchBlock.OPEN) != clear) {
                level.setBlock(at, state.setValue(IrisHatchBlock.OPEN, clear), Block.UPDATE_CLIENTS);
            }
            if (level.getBlockEntity(at) instanceof IrisHatchBlockEntity iris) {
                iris.moved(now, target, width, height, i, j, at.equals(drawer), speed);
            }
        }
    }

    /**
     * The iris changed shape: it goes on where it was going, or fully open if a signal holds it, worked out for its new size.
     *
     * @param placed whether the block at {@code pos} was just placed into it, so that how far open it stands says nothing yet
     * @param told   whether addons are told if the door opens or shuts by it: not when a block of it was moved away, as Sable takes a vessel up or sets it down
     */
    static void settle(Level level, BlockPos pos, boolean placed, boolean told) {
        List<BlockPos> door = door(level, pos);
        if (door.isEmpty()) {
            return;
        }
        float target = 0f;
        for (BlockPos at : door) {
            if (!at.equals(pos)) {
                target = target(level, at);
                break;
            }
        }
        if (powered(level, pos)) {
            target = 1f;
        }
        List<Float> were = door.stream().filter(at -> !placed || door.size() == 1 || !at.equals(pos)).map(at -> target(level, at)).toList();
        apply(level, door, target);
        if (told) {
            HullDoors.tellMoved(level, door, DoorGroups.settledFrom(were, target), target);
        }
    }

    static void followRedstone(Level level, BlockPos pos) {
        boolean powered = powered(level, pos);
        if (powered && target(level, pos) < 1f) {
            setOpenness(level, pos, 1f, null);
        } else if (!powered && target(level, pos) > 0f) {
            setOpenness(level, pos, 0f, null);
        }
    }
}
