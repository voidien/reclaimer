package com.voidreclaimer.debug.showcase;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Where every exhibit stands: one row per {@link Wing} and 64-block slots along it, so each exhibit has a box of its own that no other
 * exhibit, scene or GameTest uses. The showcase's origin is far out at negative x, where nothing else builds, and at y 600, above any
 * wreck. GameTests make their own grids at x 400 000 and beyond. Pure, so it can be unit tested.
 */
public record ShowcaseGrid(BlockPos origin) {
    /** The showcase in a world. */
    public static final ShowcaseGrid WORLD = new ShowcaseGrid(new BlockPos(-48_000, 600, -48_000));
    public static final int ROW_PITCH = 320;
    public static final int SLOT_PITCH = 64;
    /** Where slot 0 starts along its row: the hub's width east of the origin. */
    public static final int FIRST_SLOT = 128;
    /** How far a slot's box reaches to the front and back of its row, below and above its floor. */
    public static final int HALF_DEPTH = 96;
    public static final int BELOW = 64;
    public static final int ABOVE = 160;

    /** The middle of the floor of an exhibit at {@code slot} that takes {@code span} slots. */
    public BlockPos anchor(Wing wing, int slot, int span) {
        int start = origin.getX() + FIRST_SLOT + SLOT_PITCH * slot;
        return new BlockPos(start + SLOT_PITCH * Math.max(1, span) / 2, origin.getY(), origin.getZ() + ROW_PITCH * wing.row());
    }

    /** The whole box reserved for it: no other exhibit may reach into it. */
    public BoundingBox reserved(Wing wing, int slot, int span) {
        int start = origin.getX() + FIRST_SLOT + SLOT_PITCH * slot;
        int z = origin.getZ() + ROW_PITCH * wing.row();
        return new BoundingBox(start, origin.getY() - BELOW, z - HALF_DEPTH, start + SLOT_PITCH * Math.max(1, span) - 1, origin.getY() + ABOVE,
                z + HALF_DEPTH);
    }

    /** The hub's place: west of every row's first slot, on the hub's row. */
    public BlockPos hub() {
        return new BlockPos(origin.getX() + FIRST_SLOT / 2, origin.getY(), origin.getZ());
    }
}
