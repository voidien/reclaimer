package com.voidreclaimer.hull;

import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A door of many blocks that a computer can open partway and at a speed (the owner's ask of 2026-11-04): the Sliding Hatch and the
 * Iris Hatch. One peripheral and {@link HullDoors} speak to either through this.
 */
public interface MovingDoor {
    /** The blocks of the door at {@code pos}, it first; empty if there is none. */
    List<BlockPos> door(Level level, BlockPos pos);

    /** Whether a redstone signal at any of its blocks holds it fully open. */
    boolean powered(Level level, BlockPos pos);

    /** How far open it is going, 0 shut to 1 open. */
    float target(Level level, BlockPos pos);

    boolean isMoving(Level level, BlockPos pos);

    float speed(Level level, BlockPos pos);

    /** Sends the whole door toward {@code openness}; returns whether it moved. */
    boolean setOpenness(Level level, BlockPos pos, float openness, @Nullable Player player);

    void setSpeed(Level level, BlockPos pos, double speed);

    /** Its size, for a computer: how many blocks, and how far it moves or how wide it is. */
    Map<String, Object> size(Level level, BlockPos pos);

    /** The moving door {@code state} is part of, or none. */
    @Nullable
    static MovingDoor of(BlockState state) {
        if (state.getBlock() instanceof SlidingHatchBlock) {
            return SLIDING;
        }
        if (state.getBlock() instanceof IrisHatchBlock) {
            return IRIS;
        }
        return null;
    }

    MovingDoor SLIDING = new MovingDoor() {
        @Override
        public List<BlockPos> door(Level level, BlockPos pos) {
            return SlidingHatches.door(level, pos);
        }

        @Override
        public boolean powered(Level level, BlockPos pos) {
            return SlidingHatches.powered(level, pos);
        }

        @Override
        public float target(Level level, BlockPos pos) {
            return SlidingHatches.target(level, pos);
        }

        @Override
        public boolean isMoving(Level level, BlockPos pos) {
            return SlidingHatches.isMoving(level, pos);
        }

        @Override
        public float speed(Level level, BlockPos pos) {
            return SlidingHatches.speed(level, pos);
        }

        @Override
        public boolean setOpenness(Level level, BlockPos pos, float openness, @Nullable Player player) {
            return SlidingHatches.setOpenness(level, pos, openness, player);
        }

        @Override
        public void setSpeed(Level level, BlockPos pos, double speed) {
            SlidingHatches.setSpeed(level, pos, speed);
        }

        @Override
        public Map<String, Object> size(Level level, BlockPos pos) {
            // Measured from the door as it stands, as the iris's is.
            List<BlockPos> door = door(level, pos);
            Map<String, Object> size = new java.util.LinkedHashMap<>();
            size.put("blocks", door.size());
            if (door.isEmpty()) {
                size.put("travel", 0);
                return size;
            }
            net.minecraft.core.Direction.Axis along = level.getBlockState(pos).getValue(SlidingHatchBlock.SLIDE).getAxis();
            size.put("travel", DoorGroups.extent(door.stream().map(at -> at.get(along)).toList()));
            return size;
        }
    };

    MovingDoor IRIS = new MovingDoor() {
        @Override
        public List<BlockPos> door(Level level, BlockPos pos) {
            return IrisHatches.door(level, pos);
        }

        @Override
        public boolean powered(Level level, BlockPos pos) {
            return IrisHatches.powered(level, pos);
        }

        @Override
        public float target(Level level, BlockPos pos) {
            return IrisHatches.target(level, pos);
        }

        @Override
        public boolean isMoving(Level level, BlockPos pos) {
            return IrisHatches.isMoving(level, pos);
        }

        @Override
        public float speed(Level level, BlockPos pos) {
            return IrisHatches.speed(level, pos);
        }

        @Override
        public boolean setOpenness(Level level, BlockPos pos, float openness, @Nullable Player player) {
            return IrisHatches.setOpenness(level, pos, openness, player);
        }

        @Override
        public void setSpeed(Level level, BlockPos pos, double speed) {
            IrisHatches.setSpeed(level, pos, speed);
        }

        @Override
        public Map<String, Object> size(Level level, BlockPos pos) {
            // Measured from the iris as it stands, not from what its segments last heard: one placed by command hasn't moved yet.
            List<BlockPos> door = door(level, pos);
            Map<String, Object> size = new java.util.LinkedHashMap<>();
            size.put("blocks", door.size());
            if (door.isEmpty()) {
                size.put("width", 0);
                size.put("height", 0);
                return size;
            }
            net.minecraft.core.Direction.Axis axis = level.getBlockState(pos).getValue(IrisHatchBlock.AXIS);
            size.put("width", DoorGroups.extent(door.stream().map(at -> IrisHatches.across(at, axis)).toList()));
            size.put("height", DoorGroups.extent(door.stream().map(at -> IrisHatches.up(at, axis)).toList()));
            return size;
        }
    };
}
