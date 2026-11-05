package com.voidreclaimer.debug.showcase.ships;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;

/**
 * Where everything in the hatches exhibit's hull room goes, from the exhibit's anchor: a box of hull plate whose north wall, the one a
 * visitor faces, holds a 4 x 3 Sliding Hatch door, a Hull Door and a 3 x 3 Iris Hatch under a row of viewports, with a Hull Hatch in
 * the floor, the ceiling and the east wall, and a ceiling row of Light Strips between two Hull Lamps. Pure, so its layout is unit tested.
 */
final class HatchRoom {
    static final int WEST = -10;
    static final int EAST = 10;
    static final int NORTH = 0;
    static final int SOUTH = 8;
    static final int FLOOR = -1;
    static final int CEILING = 5;

    /** The Sliding Hatch door: it slides west, into the wall beside it, which is wider than the door. */
    static final List<BlockPos> SLIDING = box(-5, 0, NORTH, -2, 2, NORTH);
    static final List<BlockPos> IRIS = box(4, 0, NORTH, 6, 2, NORTH);
    /** The Hull Door's lower half; its upper half is above it. */
    static final BlockPos DOOR = new BlockPos(1, 0, NORTH);
    static final List<BlockPos> VIEWPORTS = box(WEST + 1, 3, NORTH, EAST - 1, 3, NORTH);
    static final BlockPos FLOOR_HATCH = new BlockPos(-3, FLOOR, 5);
    static final BlockPos CEILING_HATCH = new BlockPos(2, CEILING, 5);
    static final BlockPos WALL_HATCH = new BlockPos(EAST, 1, 5);
    /** Light Strips under the ceiling, touching each other and a Hull Lamp at each end, so power put into one lamp reaches all. */
    static final List<BlockPos> STRIPS = box(-4, CEILING - 1, 4, 4, CEILING - 1, 4);
    static final List<BlockPos> LAMPS = List.of(new BlockPos(-5, CEILING - 1, 4), new BlockPos(5, CEILING - 1, 4));

    private HatchRoom() {}

    /** Every block of the box between both corners, both included. */
    static List<BlockPos> box(int x1, int y1, int z1, int x2, int y2, int z2) {
        List<BlockPos> out = new ArrayList<>();
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) {
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                    out.add(new BlockPos(x, y, z));
                }
            }
        }
        return out;
    }

    /** What fills a hole in the room's shell: doors, hatches and viewports. */
    static Set<BlockPos> openings() {
        Set<BlockPos> out = new HashSet<>();
        out.addAll(SLIDING);
        out.addAll(IRIS);
        out.add(DOOR);
        out.add(DOOR.above());
        out.addAll(VIEWPORTS);
        out.add(FLOOR_HATCH);
        out.add(CEILING_HATCH);
        out.add(WALL_HATCH);
        return out;
    }

    /** Whether {@code at} is on the room's shell: its walls, floor or ceiling. */
    static boolean onShell(BlockPos at) {
        boolean inside = at.getX() >= WEST && at.getX() <= EAST && at.getY() >= FLOOR && at.getY() <= CEILING && at.getZ() >= NORTH && at.getZ() <= SOUTH;
        boolean edge = at.getX() == WEST || at.getX() == EAST || at.getY() == FLOOR || at.getY() == CEILING || at.getZ() == NORTH || at.getZ() == SOUTH;
        return inside && edge;
    }

    /** The shell's plain hull plate: every block of it but the openings. */
    static List<BlockPos> plate() {
        Set<BlockPos> holes = openings();
        return box(WEST, FLOOR, NORTH, EAST, CEILING, SOUTH).stream().filter(HatchRoom::onShell).filter(at -> !holes.contains(at)).toList();
    }
}
