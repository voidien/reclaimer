package com.voidreclaimer.client.render;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * Where on a plate's sheet a point of a block's face lies. A sheet is {@link #BLOCKS} x {@link #BLOCKS} blocks of plate that repeat over
 * the whole world ({@code tools/art/plates/make_plates.py}), so the plates of a hull join into bigger panels, whatever shape each block
 * is cut to. A face is read as the game reads a full block's: seen from outside, across to the right and down.
 */
public final class PlateSheet {
    /** A sheet's width and height in blocks. */
    public static final int BLOCKS = 4;
    /** How many places a face can have on its sheet. */
    public static final int PLACES = BLOCKS * BLOCKS;

    private PlateSheet() {}

    /** A block's position as the sheet sees it: where it is in the repeat, along each axis. */
    public static int key(BlockPos pos) {
        return Math.floorMod(pos.getX(), BLOCKS) | Math.floorMod(pos.getY(), BLOCKS) << 4 | Math.floorMod(pos.getZ(), BLOCKS) << 8;
    }

    /** The place (0 to 15) on the sheet of a face of the block with this {@link #key}: its column, and its row times four. */
    public static int place(int key, Direction face) {
        int x = key & 15;
        int y = key >> 4 & 15;
        int z = key >> 8 & 15;
        int last = BLOCKS - 1;
        int column = switch (face) {
            case DOWN, UP, SOUTH -> x;
            case NORTH -> last - x;
            case WEST -> z;
            case EAST -> last - z;
        };
        int row = switch (face) {
            case UP -> z;
            case DOWN -> last - z;
            default -> last - y;
        };
        return column + row * BLOCKS;
    }

    /** How far across the sheet (0 to 1) a point of the block lies, seen on this face at this place. */
    public static float across(int place, Direction face, float x, float z) {
        float local = switch (face) {
            case DOWN, UP, SOUTH -> x;
            case NORTH -> 1 - x;
            case WEST -> z;
            case EAST -> 1 - z;
        };
        return (place % BLOCKS + local) / BLOCKS;
    }

    /** How far down the sheet (0 to 1) a point of the block lies, seen on this face at this place. */
    public static float down(int place, Direction face, float y, float z) {
        float local = switch (face) {
            case UP -> z;
            case DOWN -> 1 - z;
            default -> 1 - y;
        };
        return (place / BLOCKS + local) / BLOCKS;
    }
}
