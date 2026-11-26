package com.voidreclaimer.launch;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * The launch complex's footprint, pure: a {@value #SIZE} x {@value #SIZE} square pad in front of the Launch Controller,
 * which sits in the middle of the pad's near edge. The ring is the pad's outer row of cells without the controller; the
 * interior is everything inside the ring. Cells are addressed as (across, forward) from the controller: across is positive
 * to the controller's right (clockwise from its facing), forward is along its facing.
 */
public final class LaunchPad {
    /** The pad's width and depth in blocks (the model's pad is 15.25 blocks across). */
    public static final int SIZE = 15;
    public static final int HALF = SIZE / 2;
    /** How far up the gun's mouth is at full wind-up, when it fires. {@code LaunchPadTest} reads this from the model. */
    public static final double MUZZLE_HEIGHT = 10.95;
    /** How far past the pad's centre the gun's mouth is: the barrel leans away from the controller. */
    public static final double MUZZLE_FORWARD = 7.39;

    private LaunchPad() {}

    /** The cell {@code across} blocks to the controller's right and {@code forward} blocks along its facing. */
    public static BlockPos cell(BlockPos controller, Direction facing, int across, int forward) {
        Direction right = facing.getClockWise();
        return controller.offset(right.getStepX() * across + facing.getStepX() * forward, 0,
                right.getStepZ() * across + facing.getStepZ() * forward);
    }

    /**
     * The way a controller faces when it is set: the horizontal way its player looks most, as before, unless that would run it along a
     * line of ring blocks (a frame block on both sides along the look, none on both sides across it). Then it turns across the line, to
     * the side the player looks toward more, so the pad is in front of it and the line is its near edge (the owner's answer of 2026-11-26,
     * row n1126b-controller-faces-pad). Pure.
     *
     * @param looks the ways the player looks, most first ({@code Direction.orderedByNearest} of the player)
     * @param frame whether the block beside the controller on that side is a ring block
     */
    public static Direction facingWhenSet(Direction[] looks, java.util.function.Predicate<Direction> frame) {
        Direction first = null;
        Direction across = null;
        for (Direction look : looks) {
            if (look.getAxis().isHorizontal()) {
                if (first == null) {
                    first = look;
                } else if (across == null && look.getAxis() != first.getAxis()) {
                    across = look;
                }
            }
        }
        if (first == null) {
            return Direction.NORTH;
        }
        boolean alongALine = frame.test(first) && frame.test(first.getOpposite());
        Direction side = across != null ? across : first.getClockWise();
        boolean lineAcrossToo = frame.test(side) || frame.test(side.getOpposite());
        return alongALine && !lineAcrossToo ? side : first;
    }

    /** The pad's centre cell, {@link #HALF} blocks in front of the controller. */
    public static BlockPos centre(BlockPos controller, Direction facing) {
        return cell(controller, facing, 0, HALF);
    }

    /** Where payloads leave: the mouth of the gun, leaning out over the far side of the pad. */
    public static Vec3 muzzle(BlockPos controller, Direction facing) {
        return Vec3.atBottomCenterOf(centre(controller, facing))
                .add(facing.getStepX() * MUZZLE_FORWARD, MUZZLE_HEIGHT, facing.getStepZ() * MUZZLE_FORWARD);
    }

    /**
     * Whether {@code cell} is one of the pad's cells, ring or interior, of a controller at {@code controller} facing {@code facing}:
     * on its level, within the {@value #SIZE} x {@value #SIZE} square in front of it, and not the controller's own cell.
     */
    public static boolean onPad(BlockPos controller, Direction facing, BlockPos cell) {
        if (cell.getY() != controller.getY() || cell.equals(controller)) {
            return false;
        }
        Direction right = facing.getClockWise();
        int dx = cell.getX() - controller.getX();
        int dz = cell.getZ() - controller.getZ();
        int across = dx * right.getStepX() + dz * right.getStepZ();
        int forward = dx * facing.getStepX() + dz * facing.getStepZ();
        return across >= -HALF && across <= HALF && forward >= 0 && forward < SIZE;
    }

    /** The pad's outer row of cells, without the controller's own cell: these must be frame blocks. */
    public static List<BlockPos> ring(BlockPos controller, Direction facing) {
        List<BlockPos> cells = new ArrayList<>(4 * SIZE - 4 - 1);
        for (int across = -HALF; across <= HALF; across++) {
            for (int forward = 0; forward < SIZE; forward++) {
                boolean edge = across == -HALF || across == HALF || forward == 0 || forward == SIZE - 1;
                if (edge && !(across == 0 && forward == 0)) {
                    cells.add(cell(controller, facing, across, forward));
                }
            }
        }
        return cells;
    }

    /** The cells inside the ring: these are filled by invisible pad blocks while the complex is assembled. */
    public static List<BlockPos> interior(BlockPos controller, Direction facing) {
        List<BlockPos> cells = new ArrayList<>((SIZE - 2) * (SIZE - 2));
        for (int across = -HALF + 1; across <= HALF - 1; across++) {
            for (int forward = 1; forward < SIZE - 1; forward++) {
                cells.add(cell(controller, facing, across, forward));
            }
        }
        return cells;
    }
}
