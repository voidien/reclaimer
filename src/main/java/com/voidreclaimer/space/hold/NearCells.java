package com.voidreclaimer.space.hold;

import java.util.BitSet;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * The block cells of a reach that lie near any of some boxes: those a box, grown by a margin, overlaps. A parked big body's sweep reads
 * only these of its ship's blocks ({@link Holds#partsNear}), not every cell of the one box around all of its boxes: a long body lying
 * across its deck has three times the cells in that box that it has near its own (perf_parked, 2026-12-10), and the block reads were
 * most of the client's worst held tick.
 */
final class NearCells {
    private final int x0, y0, z0, sizeX, sizeY, sizeZ;
    private final BitSet cells;

    private NearCells(int x0, int y0, int z0, int x1, int y1, int z1) {
        this.x0 = x0;
        this.y0 = y0;
        this.z0 = z0;
        this.sizeX = Math.max(0, x1 - x0 + 1);
        this.sizeY = Math.max(0, y1 - y0 + 1);
        this.sizeZ = Math.max(0, z1 - z0 + 1);
        this.cells = new BitSet(sizeX * sizeY * sizeZ);
    }

    /** The cells of {@code reach} (by the floors of its corners, as {@link Holds#parts} walks them) that {@code boxes}, each grown by {@code margin}, overlap. */
    static NearCells of(AABB reach, List<AABB> boxes, double margin) {
        NearCells near = new NearCells(Mth.floor(reach.minX), Mth.floor(reach.minY), Mth.floor(reach.minZ), Mth.floor(reach.maxX),
                Mth.floor(reach.maxY), Mth.floor(reach.maxZ));
        for (AABB box : boxes) {
            near.mark(box.inflate(margin));
        }
        return near;
    }

    private void mark(AABB box) {
        int fromX = Math.max(x0, Mth.floor(box.minX)), toX = Math.min(x0 + sizeX - 1, Mth.floor(box.maxX));
        int fromY = Math.max(y0, Mth.floor(box.minY)), toY = Math.min(y0 + sizeY - 1, Mth.floor(box.maxY));
        int fromZ = Math.max(z0, Mth.floor(box.minZ)), toZ = Math.min(z0 + sizeZ - 1, Mth.floor(box.maxZ));
        for (int x = fromX; x <= toX; x++) {
            for (int y = fromY; y <= toY; y++) {
                int row = ((x - x0) * sizeY + (y - y0)) * sizeZ - z0;
                if (fromZ <= toZ) {
                    cells.set(row + fromZ, row + toZ + 1);
                }
            }
        }
    }

    /** Whether the cell at {@code x, y, z} is near a box; a cell outside the reach never is. */
    boolean has(int x, int y, int z) {
        if (x < x0 || y < y0 || z < z0 || x >= x0 + sizeX || y >= y0 + sizeY || z >= z0 + sizeZ) {
            return false;
        }
        return cells.get(((x - x0) * sizeY + (y - y0)) * sizeZ + (z - z0));
    }

    /** How many cells are near a box. */
    int count() {
        return cells.cardinality();
    }
}
