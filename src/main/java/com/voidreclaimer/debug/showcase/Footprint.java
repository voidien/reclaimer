package com.voidreclaimer.debug.showcase;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The room an exhibit takes, from its anchor (the middle of its floor's top, y 0): what is cleared before it is built, held while it
 * builds, and recorded for the next build. Keep it tight, as every chunk in it is loaded.
 */
public record Footprint(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
    /** A slot's worth less a gap of 4 at each side: 56 across per slot, 16 down and 48 up, 40 to the front and back. */
    public static Footprint slot(int span) {
        int half = ShowcaseGrid.SLOT_PITCH * Math.max(1, span) / 2 - 4;
        return new Footprint(-half, -16, -40, half - 1, 48, 40);
    }

    public Footprint {
        if (minX > maxX || minY > maxY || minZ > maxZ) {
            throw new IllegalArgumentException("an empty footprint: " + minX + " " + minY + " " + minZ + " to " + maxX + " " + maxY + " " + maxZ);
        }
    }

    /** It in the world, at {@code anchor}. */
    public BoundingBox at(BlockPos anchor) {
        return new BoundingBox(anchor.getX() + minX, anchor.getY() + minY, anchor.getZ() + minZ, anchor.getX() + maxX, anchor.getY() + maxY,
                anchor.getZ() + maxZ);
    }
}
