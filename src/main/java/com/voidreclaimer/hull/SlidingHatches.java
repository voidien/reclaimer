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
 * Sliding Hatch doors: touching hatches across the same axis that slide the same way are one door (the owner's answer of 2026-11-04),
 * up to {@link DoorGroups#MOST} blocks. A door moves as one, open, shut, or partway and at a speed a computer sets (the owner's ask of
 * the same day), and stays fully open while any of its blocks has a redstone signal.
 */
public final class SlidingHatches {
    private SlidingHatches() {}

    /** The blocks of the door that {@code pos} is part of, it first; empty if it is no sliding hatch. */
    public static List<BlockPos> door(Level level, BlockPos pos) {
        BlockState start = level.getBlockState(pos);
        if (!(start.getBlock() instanceof SlidingHatchBlock)) {
            return List.of();
        }
        Direction.Axis axis = start.getValue(SlidingHatchBlock.AXIS);
        Direction slide = start.getValue(SlidingHatchBlock.SLIDE);
        return DoorGroups.flood(pos.immutable(), at -> {
            List<BlockPos> joined = new ArrayList<>(4);
            for (Direction direction : Direction.values()) {
                if (direction.getAxis() == axis) {
                    continue;
                }
                BlockPos next = at.relative(direction);
                if (level.isLoaded(next) && joins(level.getBlockState(next), start.getBlock(), axis, slide)) {
                    joined.add(next);
                }
            }
            return joined;
        }, DoorGroups.MOST);
    }

    private static boolean joins(BlockState state, Block kind, Direction.Axis axis, Direction slide) {
        return state.is(kind) && state.getValue(SlidingHatchBlock.AXIS) == axis && state.getValue(SlidingHatchBlock.SLIDE) == slide;
    }

    /** Whether a redstone signal at any block of the door holds it open. */
    public static boolean powered(Level level, BlockPos pos) {
        return door(level, pos).stream().anyMatch(at -> level.getBlockState(at).getValue(SlidingHatchBlock.POWERED));
    }

    /** How far open the door is going, 0 shut to 1 open. */
    public static float target(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof SlidingHatchBlockEntity hatch ? hatch.target() : 0f;
    }

    /** Whether the door's panels are still on their way. */
    public static boolean isMoving(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof SlidingHatchBlockEntity hatch && hatch.isMoving(level.getGameTime());
    }

    public static float speed(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof SlidingHatchBlockEntity hatch ? hatch.speed() : 1f;
    }

    /** Opens or shuts the whole door. Returns whether it moved. */
    public static boolean setOpen(Level level, BlockPos pos, boolean open, @Nullable Player player) {
        return setOpenness(level, pos, open ? 1f : 0f, player);
    }

    /**
     * Sends the whole door toward {@code openness}, 0 shut to 1 open, with one sound. The blocks it uncovers let things through at once,
     * the rest stop them at once. Returns whether it moved.
     */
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
                0.8f + level.getRandom().nextFloat() * 0.1f);
        level.gameEvent(player, opening ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, pos);
        HullDoors.tellMoved(level, door, from, target);
        return true;
    }

    /** Sets the whole door's speed, kept in range; a door on its way carries on at it. */
    public static void setSpeed(Level level, BlockPos pos, double speed) {
        float kept = DoorGroups.speed(speed);
        for (BlockPos at : door(level, pos)) {
            if (level.getBlockEntity(at) instanceof SlidingHatchBlockEntity hatch) {
                hatch.setSpeed(kept);
            }
        }
    }

    /** The door's blocks set off toward {@code target}: each block's collision, how far it slides and where to. */
    private static void apply(Level level, List<BlockPos> door, float target) {
        Direction slide = level.getBlockState(door.get(0)).getValue(SlidingHatchBlock.SLIDE);
        if (level.getBlockState(door.get(0)).getBlock() instanceof SlidingHatchBlock kind) {
            kind.settingOff(level, door, !(level.getBlockEntity(door.get(0)) instanceof SlidingHatchBlockEntity hatch) || hatch.isShutAndStill(level.getGameTime()));
        }
        List<Integer> along = door.stream().map(at -> along(at, slide)).toList();
        int width = DoorGroups.extent(along);
        int wall = along.stream().mapToInt(Integer::intValue).max().orElse(0);
        float speed = speed(level, door.get(0));
        long now = level.getGameTime();
        for (int i = 0; i < door.size(); i++) {
            BlockPos at = door.get(i);
            BlockState state = level.getBlockState(at);
            boolean clear = DoorGroups.clear(wall - along.get(i), width, target);
            if (state.getValue(SlidingHatchBlock.OPEN) != clear) {
                level.setBlock(at, state.setValue(SlidingHatchBlock.OPEN, clear), Block.UPDATE_CLIENTS);
            }
            if (level.getBlockEntity(at) instanceof SlidingHatchBlockEntity hatch) {
                if (hatch.speed() != speed) {
                    hatch.setSpeed(speed);
                }
                hatch.moved(now, width, target);
            }
        }
    }

    /** How many blocks of its own door lie between the hatch at {@code pos} and the frame it slides into, in its own row. */
    public static int beyond(Level level, BlockPos pos, BlockState state) {
        Direction slide = state.getValue(SlidingHatchBlock.SLIDE);
        BlockPos.MutableBlockPos next = pos.mutable().move(slide);
        int count = 0;
        while (count < DoorGroups.MOST && level.isLoaded(next) && joins(level.getBlockState(next), state.getBlock(), state.getValue(SlidingHatchBlock.AXIS), slide)) {
            count++;
            next.move(slide);
        }
        return count;
    }

    /** How many blocks a door is long, along the way it opens. */
    static int width(List<BlockPos> door, Direction slide) {
        return DoorGroups.extent(door.stream().map(at -> along(at, slide)).toList());
    }

    /** A block's place along the way the door slides: larger nearer the wall it slides into. */
    private static int along(BlockPos pos, Direction slide) {
        return pos.getX() * slide.getStepX() + pos.getY() * slide.getStepY() + pos.getZ() * slide.getStepZ();
    }

    /**
     * A door changed shape (a block placed into it or taken out): it goes on where it was going, or fully open if a signal holds it, with
     * every block's slide and collision worked out again for its new width.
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

    /** A block's signal changed: the door opens fully while any of its blocks has one, and shuts when the last goes. */
    static void followRedstone(Level level, BlockPos pos) {
        boolean powered = powered(level, pos);
        if (powered && target(level, pos) < 1f) {
            setOpenness(level, pos, 1f, null);
        } else if (!powered && target(level, pos) > 0f) {
            setOpenness(level, pos, 0f, null);
        }
    }
}
